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

@NullMarked
public final class Refusals {

    private final Messages messages;
    private final Effects effects;
    private final PlayerNamesOfPlots owners;
    private final Supplier<PluginSettings.Protection> settings;

    private final Map<UUID, Map<PlotAccess.Reason, Instant>> told = new ConcurrentHashMap<>();

    private final Map<UUID, Map<PlotFlag, Instant>> toldAboutFlags = new ConcurrentHashMap<>();

    private final Map<UUID, Map<String, Instant>> toldAboutOther = new ConcurrentHashMap<>();

    private static final String FULL = "full";

    private static final String WALL = "wall";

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
                    case BEING_JUDGED -> false;
                    case ALLOWED -> true;
                };
        if (!ranAList) {
            sendOwnLine(player, decision);
        }
    }

    public void sayEditWasHeld(Player player) {
        Objects.requireNonNull(player, "player");
        if (!effects.run(player, settings.get().onEdit())) {
            messages.send(player, Keys.REFUSED_EDIT);
        }
    }

    public void sayFlagOff(Player player, PlotFlag flag) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(flag, "flag");
        if (!dueATellingAbout(player.getUniqueId(), flag)) {
            return;
        }
        messages.send(player, Keys.REFUSED_FLAG_OFF, Text.placeholder("flag", FlagNames.of(messages, player, flag)));
    }

    public void sayPlotIsFull(Player player) {
        Objects.requireNonNull(player, "player");
        if (due(toldAboutOther.computeIfAbsent(player.getUniqueId(), key -> new ConcurrentHashMap<>()), FULL)) {
            messages.send(player, Keys.REFUSED_PLOT_FULL);
        }
    }

    public void sayWallIsLocked(Player player) {
        Objects.requireNonNull(player, "player");
        if (due(toldAboutOther.computeIfAbsent(player.getUniqueId(), key -> new ConcurrentHashMap<>()), WALL)) {
            messages.send(player, Keys.REFUSED_WALL);
        }
    }

    public void sayBlockIsForbidden(Player player, String block) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(block, "block");
        if (due(toldAboutOther.computeIfAbsent(player.getUniqueId(), key -> new ConcurrentHashMap<>()), block)) {
            messages.send(player, Keys.REFUSED_FORBIDDEN_BLOCK, Text.placeholder("block", block));
        }
    }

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
            case ALLOWED -> {}
        }
    }

    private boolean dueATelling(UUID player, PlotAccess.Reason reason) {
        return due(told.computeIfAbsent(player, key -> new ConcurrentHashMap<>()), reason);
    }

    private boolean dueATellingAbout(UUID player, PlotFlag flag) {
        return due(toldAboutFlags.computeIfAbsent(player, key -> new ConcurrentHashMap<>()), flag);
    }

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
