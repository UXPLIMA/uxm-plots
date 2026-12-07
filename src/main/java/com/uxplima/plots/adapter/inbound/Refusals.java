package com.uxplima.plots.adapter.inbound;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Telling a player they may not, without telling them twenty times.
 *
 * <p>A player mining along a wall fires a refusal several times a second, and a plugin that answers every
 * one of them is a plugin whose chat is unreadable. So the same player is told the same thing at most once
 * per cooldown, per reason: being told you may not build and being told you are banned are two different
 * pieces of news and neither should silence the other.
 *
 * <p>What is said is the operator's list when they wrote one, and this plugin's own line when they did not.
 * The fallback is the one that reaches a player in the language they chose, which is why it is the default
 * rather than a line in {@code config.conf}.
 */
@NullMarked
public final class Refusals {

    private final Messages messages;
    private final Effects effects;
    private final PlayerNamesOfPlots owners;
    private final Supplier<PluginSettings.Protection> settings;

    /** When each player was last told each thing. Bounded by who is online, and cleared as they leave. */
    private final Map<UUID, Map<PlotAccess.Reason, Instant>> told = new ConcurrentHashMap<>();

    /** The same, for the flags, which are their own piece of news and do not silence a refusal. */
    private final Map<UUID, Map<PlotFlag, Instant>> toldAboutFlags = new ConcurrentHashMap<>();

    /** The news that is not a reason and not a flag, keyed by its own name. */
    private final Map<UUID, Map<String, Instant>> toldAboutOther = new ConcurrentHashMap<>();

    /** The key the "this plot is holding as much as it may" line is remembered under. */
    private static final String FULL = "full";

    private static final String WALL = "wall";

    /** What turns a plot's owner id into a name, which the "this belongs to" line needs. */
    @FunctionalInterface
    public interface PlayerNamesOfPlots {
        String of(UUID player);
    }

    public Refusals(
            Messages messages,
            Effects effects,
            PlayerNamesOfPlots owners,
            Supplier<PluginSettings.Protection> settings) {
        this.messages = Objects.requireNonNull(messages, "messages");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.owners = Objects.requireNonNull(owners, "owners");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * Say why, unless this player has already been told lately.
     *
     * <p>Called from the region thread the event arrived on. Everything it sends is a packet, which is the
     * one thing a player is happy to be asked for from anywhere.
     */
    public void say(Player player, PlotAccess.Decision decision) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(decision, "decision");
        if (decision.allowed() || !dueATelling(player.getUniqueId(), decision.reason())) {
            return;
        }
        PluginSettings.Protection protection = settings.get();
        boolean ranAList =
                switch (decision.reason()) {
                    case ROAD -> effects.run(player, protection.onRoad());
                    case UNCLAIMED -> effects.run(player, protection.onUnclaimed());
                    case NOT_TRUSTED -> effects.run(player, protection.onNotTrusted());
                    case BANNED -> effects.run(player, protection.onBanned());
                    // No effect list of its own. A contest freeze is rare, it is temporary, and the line
                    // that names the contest says more than any sound an operator could pick for it.
                    case BEING_JUDGED -> false;
                    case ALLOWED -> true;
                };
        if (!ranAList) {
            sendOwnLine(player, decision);
        }
    }

    /**
     * Say that an edit was held inside the plot they may build on.
     *
     * <p>Once for the whole edit, because an edit that crossed the boundary crossed it for every block on
     * the far side. The cooldown the other refusals use is not applied: the editor already tells them how
     * many blocks it changed, and a line that does not arrive beside that number is a line that reads as
     * the plugin having done nothing.
     */
    public void sayEditWasHeld(Player player) {
        Objects.requireNonNull(player, "player");
        if (!effects.run(player, settings.get().onEdit())) {
            messages.send(player, Keys.REFUSED_EDIT);
        }
    }

    /**
     * Say that a flag stops this, which is a different sentence from "you may not".
     *
     * <p>A flag refuses the owner as well, so the line names the flag rather than the plot: an owner who
     * turned their own doors off meant it, usually because their build is a museum, and telling them they
     * are not trusted on their own plot would be nonsense.
     */
    public void sayFlagOff(Player player, PlotFlag flag) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(flag, "flag");
        if (!dueATellingAbout(player.getUniqueId(), flag)) {
            return;
        }
        messages.send(player, Keys.REFUSED_FLAG_OFF, Text.placeholder("flag", FlagNames.of(messages, player, flag)));
    }

    /**
     * Say that the plot is holding as many things as it may.
     *
     * <p>Its own cooldown key, so it neither silences a refusal nor is silenced by one: a player placing a
     * row of minecarts and hitting the cap wants to know why the row stopped.
     */
    public void sayPlotIsFull(Player player) {
        Objects.requireNonNull(player, "player");
        if (due(toldAboutOther.computeIfAbsent(player.getUniqueId(), key -> new ConcurrentHashMap<>()), FULL)) {
            messages.send(player, Keys.REFUSED_PLOT_FULL);
        }
    }

    /**
     * Say that the wall round a plot is the world's and not the owner's.
     *
     * <p>Its own line, because the owner is the one who reads it most: telling them they are not trusted
     * on their own plot would be wrong, and the line has to say what the block is.
     */
    public void sayWallIsLocked(Player player) {
        Objects.requireNonNull(player, "player");
        if (due(toldAboutOther.computeIfAbsent(player.getUniqueId(), key -> new ConcurrentHashMap<>()), WALL)) {
            messages.send(player, Keys.REFUSED_WALL);
        }
    }

    /** Say that a block is not one this server lets anybody put down. */
    public void sayBlockIsForbidden(Player player, String block) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(block, "block");
        if (due(toldAboutOther.computeIfAbsent(player.getUniqueId(), key -> new ConcurrentHashMap<>()), block)) {
            messages.send(player, Keys.REFUSED_FORBIDDEN_BLOCK, Text.placeholder("block", block));
        }
    }

    /** Forget a player, which a quit does, so the maps never outgrow who is online. */
    public void forget(UUID player) {
        told.remove(player);
        toldAboutFlags.remove(player);
        toldAboutOther.remove(player);
    }

    private void sendOwnLine(Player player, PlotAccess.Decision decision) {
        switch (decision.reason()) {
            case ROAD -> messages.send(player, Keys.REFUSED_ON_ROAD);
            case UNCLAIMED -> messages.send(player, Keys.REFUSED_UNCLAIMED);
            case BANNED -> messages.send(player, Keys.REFUSED_BANNED);
            case NOT_TRUSTED ->
                messages.send(
                        player,
                        Keys.REFUSED_NOT_TRUSTED,
                        Text.placeholder(
                                "owner",
                                decision.plot().map(Plot::owner).map(owners::of).orElse("")));
            case BEING_JUDGED -> messages.send(player, Keys.REFUSED_BEING_JUDGED);
            case ALLOWED -> {
                // Nothing is said about something that was allowed.
            }
        }
    }

    /**
     * Whether enough time has passed to say this again.
     *
     * <p>The clock is the wall clock rather than a tick count, because this runs on whichever region owns
     * the block and a tick there is not a tick anywhere else.
     */
    private boolean dueATelling(UUID player, PlotAccess.Reason reason) {
        return due(told.computeIfAbsent(player, key -> new ConcurrentHashMap<>()), reason);
    }

    private boolean dueATellingAbout(UUID player, PlotFlag flag) {
        return due(toldAboutFlags.computeIfAbsent(player, key -> new ConcurrentHashMap<>()), flag);
    }

    /** One cooldown, over whatever the news is keyed by. */
    private <K> boolean due(Map<K, Instant> theirs, K about) {
        Duration wait = settings.get().refusalCooldown();
        if (wait.isZero()) {
            return true;
        }
        Instant now = Instant.now();
        Instant last = theirs.get(about);
        if (last != null && last.plus(wait).isAfter(now)) {
            return false;
        }
        theirs.put(about, now);
        return true;
    }
}
