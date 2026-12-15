package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import net.kyori.adventure.bossbar.BossBar;

import com.uxplima.plots.adapter.outbound.PhaseWords;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.adapter.outbound.ReadableLengths;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ContestBossBar {

    public enum ShownTo {
        EVERYBODY,

        ENTRANTS,

        IN_A_PLOT_WORLD;

        public String id() {
            return name().toLowerCase(Locale.ROOT).replace('_', '-');
        }

        public static java.util.Optional<ShownTo> parse(String raw) {
            Objects.requireNonNull(raw, "raw");
            String wanted = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
            for (ShownTo each : values()) {
                if (each.name().equals(wanted)) {
                    return java.util.Optional.of(each);
                }
            }
            return java.util.Optional.empty();
        }
    }

    private final Server server;
    private final Messages messages;
    private final ContestEntryRepository entries;
    private final Supplier<Iterable<ContestSpec>> contests;
    private final java.util.function.Predicate<String> isAPlotWorld;
    private final Supplier<PluginSettings.Bars> settings;
    private final Clock clock;

    private final Map<String, BossBar> bars = new HashMap<>();

    public ContestBossBar(
            Server server,
            Messages messages,
            ContestEntryRepository entries,
            Supplier<Iterable<ContestSpec>> contests,
            java.util.function.Predicate<String> isAPlotWorld,
            Supplier<PluginSettings.Bars> settings,
            Clock clock) {
        this.server = Objects.requireNonNull(server, "server");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.entries = Objects.requireNonNull(entries, "entries");
        this.contests = Objects.requireNonNull(contests, "contests");
        this.isAPlotWorld = Objects.requireNonNull(isAPlotWorld, "isAPlotWorld");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void tick() {
        PluginSettings.Bars how = settings.get();
        Set<String> wanted = new LinkedHashSet<>();
        if (!how.enabled()) {
            hideEverything();
            return;
        }
        Instant now = clock.instant();
        Map<String, Set<UUID>> shown = new HashMap<>();
        for (ContestSpec contest : contests.get()) {
            ContestPhase phase = contest.phaseAt(now);
            if (!how.phases().contains(phase)) {
                continue;
            }
            for (Player watching : server.getOnlinePlayers()) {
                if (!shows(how, contest, watching)) {
                    continue;
                }
                String key = contest.id() + "/" + messages.localeOf(watching).toLanguageTag();
                wanted.add(key);
                shown.computeIfAbsent(key, made -> new HashSet<>()).add(watching.getUniqueId());
                draw(key, contest, phase, now, how, watching);
            }
        }
        bars.entrySet().removeIf(held -> {
            if (wanted.contains(held.getKey())) {
                return false;
            }
            hide(held.getValue());
            return true;
        });
        for (Map.Entry<String, BossBar> held : bars.entrySet()) {
            Set<UUID> owed = shown.getOrDefault(held.getKey(), Set.of());
            for (Player online : server.getOnlinePlayers()) {
                if (!owed.contains(online.getUniqueId())) {
                    online.hideBossBar(held.getValue());
                }
            }
        }
    }

    public void hideEverything() {
        bars.values().forEach(this::hide);
        bars.clear();
    }

    public int showing() {
        return bars.size();
    }

    private void draw(
            String key,
            ContestSpec contest,
            ContestPhase phase,
            Instant now,
            PluginSettings.Bars how,
            Player watching) {
        BossBar bar = bars.computeIfAbsent(
                key,
                made -> BossBar.bossBar(net.kyori.adventure.text.Component.empty(), 1.0f, how.colour(), how.overlay()));
        bar.name(messages.render(
                watching,
                Keys.CONTEST_BAR,
                Text.placeholder("contest", contest.name()),
                Text.placeholder("phase", PhaseWords.of(phase, messages, watching)),
                Text.placeholder("left", ReadableLengths.of(contest.schedule().phaseLeftAt(now), messages, watching))));
        bar.color(how.colour());
        bar.overlay(how.overlay());
        bar.progress((float) contest.schedule().phaseLeftFractionAt(now));
        watching.showBossBar(bar);
    }

    private boolean shows(PluginSettings.Bars how, ContestSpec contest, Player watching) {
        return switch (how.shownTo()) {
            case EVERYBODY -> true;
            case ENTRANTS ->
                entries.entryOf(contest.id(), watching.getUniqueId()).isPresent();
            case IN_A_PLOT_WORLD -> isAPlotWorld.test(watching.getWorld().getName());
        };
    }

    private void hide(BossBar bar) {
        for (Player watching : server.getOnlinePlayers()) {
            watching.hideBossBar(bar);
        }
    }
}
