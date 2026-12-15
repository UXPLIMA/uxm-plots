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

    public void claimNearest(Player player, PlotWorldSpec spec, PlotCoordinates from) {
        scheduler.async(() -> {
            Optional<PlotId> found =
                    free.nearest(spec.world(), from, settings.current().plots().autoSearchRings());
            if (found.isEmpty()) {
                messages.send(player, Keys.PLOT_AUTO_NONE_FREE);
                return;
            }
            PlotId id = found.get();
            purchases.claim(player, id, outcome -> {
                if (outcome instanceof ClaimPlot.Outcome.AlreadyClaimed) {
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

    public void goToPlot(Player player, PlotId id) {
        Optional<Plot> held = plots.find(id);
        if (held.isPresent() && held.get().isBanned(player.getUniqueId())) {
            messages.send(player, Keys.PLOT_BANNED_FROM_IT);
            return;
        }
        if (held.isPresent() && !held.get().admits(player.getUniqueId()) && !player.hasPermission(PlotAccess.BYPASS)) {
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

    private boolean gateShut(Player player, Plot plot, PlotWorldSpec world) {
        return !plot.may(player.getUniqueId(), com.uxplima.plots.domain.TrustGrade.BUILD)
                && !player.hasPermission(PlotAccess.BYPASS)
                && !replies.entryIsOpen(plot, world);
    }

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
