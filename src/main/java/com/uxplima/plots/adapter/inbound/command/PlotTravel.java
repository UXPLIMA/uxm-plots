package com.uxplima.plots.adapter.inbound.command;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.plots.adapter.inbound.PlotAccess;
import com.uxplima.plots.adapter.inbound.PlotTeleports;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.ClaimPlot;
import com.uxplima.plots.application.FindFreePlot;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Getting a player to a plot.
 *
 * <p>Four of this plugin's verbs are the same thing with a different way of naming the plot: take the
 * nearest free one and stand on it, go to one of mine, go to that id, go to one of theirs. They share a
 * refusal for a plot that has banned the player, a refusal for a world that has gone, and one teleport, and
 * holding them in the command class left the verbs buried in the machinery.
 *
 * <p>Everything here runs on the async lane, because every one of them reads the storage first. The
 * teleport itself hands the work back to the regions that own the blocks.
 */
@NullMarked
public final class PlotTravel {

    private final Messages messages;
    private final Scheduler scheduler;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final PlotTeleports teleports;
    private final PluginSettings settings;
    private final FindFreePlot free;
    private final PlotPurchases purchases;
    private final PlotReplies replies;

    /**
     * How somebody reaches a plot that is not on this server.
     *
     * <p>A supplier because the estate is built after the commands are, and a command holding it
     * directly would be a command holding null for it.
     */
    private final java.util.function.Supplier<com.uxplima.plots.adapter.inbound.CrossServerVisits> across;

    public PlotTravel(
            Messages messages,
            Scheduler scheduler,
            PlotRepository plots,
            PlotWorlds worlds,
            PlotTeleports teleports,
            PluginSettings settings,
            FindFreePlot free,
            PlotPurchases purchases,
            PlotReplies replies,
            java.util.function.Supplier<com.uxplima.plots.adapter.inbound.CrossServerVisits> across) {
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.teleports = Objects.requireNonNull(teleports, "teleports");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.free = Objects.requireNonNull(free, "free");
        this.purchases = Objects.requireNonNull(purchases, "purchases");
        this.replies = Objects.requireNonNull(replies, "replies");
        this.across = Objects.requireNonNull(across, "across");
    }

    /**
     * Find the nearest free plot, take it, and go there.
     *
     * <p>The starting point is read on the caller's thread, because where a player is belongs to the region
     * ticking them. Everything from the search on reads the storage and belongs on the async lane.
     */
    public void claimNearest(Player player, PlotWorldSpec spec, PlotCoordinates from) {
        scheduler.async(() -> {
            Optional<PlotId> found =
                    free.nearest(spec.world(), from, settings.current().plots().autoSearchRings());
            if (found.isEmpty()) {
                messages.send(player, Keys.PLOT_AUTO_NONE_FREE);
                return;
            }
            PlotId id = found.get();
            // Through the same purchase as a typed claim, so a world that charges charges here too. An
            // auto claim that skipped the price would be the free way to take every plot on the server.
            purchases.claim(player, id, outcome -> {
                if (outcome instanceof ClaimPlot.Outcome.AlreadyClaimed) {
                    // Somebody took it between the search and the claim. Saying every plot nearby is taken
                    // is the honest answer: the search is not a reservation and promising otherwise would
                    // need one.
                    messages.send(player, Keys.PLOT_AUTO_NONE_FREE);
                    return;
                }
                replies.claimed(player, outcome);
                if (outcome instanceof ClaimPlot.Outcome.Claimed) {
                    goTo(player, spec, id);
                }
            });
        });
    }

    /** Go to the numbered plot in a list, or say why there is none. */
    public void goToNumbered(Player player, List<Plot> theirs, int number, Keys whenEmpty, TagResolver... about) {
        if (theirs.isEmpty()) {
            messages.send(player, whenEmpty, about);
            return;
        }
        if (number < 1 || number > theirs.size()) {
            messages.send(
                    player,
                    Keys.PLOT_NO_SUCH_PLOT_OF_YOURS,
                    Text.placeholder("count", String.valueOf(theirs.size())),
                    Text.placeholder("index", String.valueOf(number)));
            return;
        }
        goToPlot(player, theirs.get(number - 1).id());
    }

    /**
     * Send a player to a plot, unless that plot is not letting them in.
     *
     * <p>The gate is checked here rather than in the teleport, because the teleport is a mechanism and
     * being unwelcome is a rule. An owner who has banned somebody expects the ban to keep them off the
     * plot and not merely to stop them building on it, and an owner who closed the gate halfway through a
     * build expects the same.
     *
     * <p>A ban and a closed gate are two lines, not one. A banned player has been singled out and should
     * read that; a player who arrives at a closed plot has not, and telling them they are banned starts an
     * argument with an owner who banned nobody.
     *
     * <p>Staff holding the bypass are past the gate and not past the ban: the bypass exists so somebody can
     * reach a build to look at it, and a ban is the owner's own decision about one person.
     */
    public void goToPlot(Player player, PlotId id) {
        Optional<Plot> held = plots.find(id);
        if (held.isPresent() && held.get().isBanned(player.getUniqueId())) {
            messages.send(player, Keys.PLOT_BANNED_FROM_IT);
            return;
        }
        if (held.isPresent() && !held.get().admits(player.getUniqueId()) && !player.hasPermission(PlotAccess.BYPASS)) {
            // Two refusals rather than one with the policy's name dropped into it. A closed plot is closed
            // to everybody; a trusted one is open to the people who build there, and somebody who was told
            // it "is not open to visitors" has been told the wrong thing about a plot they may well be on
            // the list for.
            messages.send(
                    player,
                    held.get().listing().policy() == com.uxplima.plots.domain.VisitPolicy.TRUSTED
                            ? Keys.PLOT_VISIT_TRUSTED_ONLY
                            : Keys.PLOT_VISIT_REFUSED,
                    Text.placeholder("policy", held.get().listing().policy().id()));
            return;
        }
        Optional<PlotWorldSpec> world = worlds.find(id.world());
        if (world.isEmpty()) {
            // Not a world here. On a network it may be a world somewhere else, and the estate knows
            // where: a plot world lives on exactly one server. On a single server this says no, which is
            // the same answer it gave before there was a network at all.
            if (!across.get().send(player, id)) {
                messages.send(player, Keys.PLOT_VISIT_NOWHERE);
            }
            return;
        }
        if (held.isPresent() && gateShut(player, held.get(), world.get())) {
            messages.send(player, Keys.PLOT_VISIT_GATE_SHUT);
            return;
        }
        goTo(player, world.get(), id);
    }

    /**
     * Whether this player would be let in, asked without a word said: the same ban, visiting policy and gate
     * {@link #goToPlot} refuses on.
     *
     * <p>The vote tour asks it of every entry left to judge, so a voter is taken to one they can enter rather than
     * told about each shut one in turn. A plot in a world this server does not hold is left to the network to answer.
     * Reads the plot store, so it belongs on the async lane.
     */
    public boolean mayEnter(Player player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");
        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return true;
        }
        if (held.get().isBanned(player.getUniqueId())) {
            return false;
        }
        if (!held.get().admits(player.getUniqueId()) && !player.hasPermission(PlotAccess.BYPASS)) {
            return false;
        }
        return worlds.find(id.world())
                .map(world -> !gateShut(player, held.get(), world))
                .orElse(true);
    }

    /**
     * Whether the owner has shut the gate on this visitor with the {@code entry} flag.
     *
     * <p>The arrival listener refuses the same step, and it refuses it silently, because a footstep refused
     * with a line is a line several times a second. Asked here first, a visit that would be turned away at
     * the wall is told why, instead of reading that it could not be sent there. The same people pass here as
     * there: whoever may build on the plot, and whoever holds the bypass.
     */
    private boolean gateShut(Player player, Plot plot, PlotWorldSpec world) {
        return !plot.may(player.getUniqueId(), com.uxplima.plots.domain.TrustGrade.BUILD)
                && !player.hasPermission(PlotAccess.BYPASS)
                && !replies.entryIsOpen(plot, world);
    }

    /**
     * The teleport itself, which says whether it worked.
     *
     * <p>Both endings are answered inside the handler, the refusal and the exception alike, so the future
     * this hands back carries nothing anybody could act on. That is why it is dropped here and nowhere
     * else: a future dropped without a handler would swallow the reason the teleport failed.
     */
    @SuppressWarnings("FutureReturnValueIgnored")
    private void goTo(Player player, PlotWorldSpec spec, PlotId id) {
        teleports.send(player, spec, id).whenComplete((arrived, failure) -> {
            if (failure != null || !Boolean.TRUE.equals(arrived)) {
                messages.send(player, Keys.PLOT_TELEPORT_FAILED);
                return;
            }
            messages.send(player, Keys.PLOT_TELEPORTED, Text.placeholder("plot", id.toString()));
        });
    }
}
