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
                    case ALLOWED -> true;
                };
        if (!ranAList) {
            sendOwnLine(player, decision);
        }
    }

    /** Forget a player, which a quit does, so the map never outgrows who is online. */
    public void forget(UUID player) {
        told.remove(player);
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
        Duration wait = settings.get().refusalCooldown();
        if (wait.isZero()) {
            return true;
        }
        Instant now = Instant.now();
        Map<PlotAccess.Reason, Instant> theirs = told.computeIfAbsent(player, key -> new ConcurrentHashMap<>());
        Instant last = theirs.get(reason);
        if (last != null && last.plus(wait).isAfter(now)) {
            return false;
        }
        theirs.put(reason, now);
        return true;
    }
}
