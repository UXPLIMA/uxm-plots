package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.time.Duration;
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

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * The bar across the top of the screen that counts a contest's phase down.
 *
 * <p>A contest is the one thing a server talks about for a week, and the thing people get wrong about it
 * is when it ends. A bar answers that without anybody typing anything.
 *
 * <p><b>One bar per contest and per language, not per player.</b> A boss bar carries one name for everybody
 * who sees it, so a single bar would be the countdown written in whatever language the file happened to be
 * read in; a bar each would be one object per player per contest, which on a full server with four contests
 * is two thousand of them. Per language is the smallest thing that is still right: two languages and four
 * contests is eight bars, however many players are watching.
 *
 * <p><b>The bar is worked out from the clock every time.</b> Nothing is counted down and nothing is stored.
 * A held number is wrong after a lag spike, wrong after a restart and wrong on the server whose tick loop
 * runs slowly, and none of those are visible to whoever wrote it. This is the same rule as everywhere else
 * in this plugin and it is the reason a contest needs no catching up at boot.
 */
@NullMarked
public final class ContestBossBar {

    /** Who a bar is shown to, as the operator writes it. */
    public enum ShownTo {

        /** Everybody online, which is what a server running one contest a month wants. */
        EVERYBODY,

        /** Only the people who entered, which keeps a weekly contest off everybody else's screen. */
        ENTRANTS,

        /** Only the people standing in a plot world, which is where a contest is anybody's business. */
        IN_A_PLOT_WORLD;

        /** The id a file writes, which is the name lowered with hyphens. */
        public String id() {
            return name().toLowerCase(Locale.ROOT).replace('_', '-');
        }

        /** Read what a file wrote, or nothing when it names none of them. */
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

    /** One bar per contest and language, held so it is not rebuilt every second. */
    private final Map<String, BossBar> bars = new HashMap<>();

    /**
     * Who each bar was put on the screen of, the last time round.
     *
     * <p>A bar is shared by everybody reading that contest in that language, and it used to come off screens
     * only when nobody at all was owed it any more. So a player who stopped being owed it while somebody
     * else still was kept it: an entrant who withdrew watched the countdown of a contest they had left, and
     * somebody who walked out of the plot worlds carried it with them, for as long as one other person in
     * their language was still owed it. Remembered per player, so each one loses it on their own.
     */
    private Map<String, Set<UUID>> viewers = new HashMap<>();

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

    /**
     * Redraw every bar and decide who is looking at it.
     *
     * <p>Runs on the global region, because it reads the roster and shows bars to players. Cheap: a handful
     * of contests, a handful of languages and one pass over the people online.
     */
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
        // Anything nobody is owed any more: a contest that closed, a language nobody online reads, a
        // setting that was turned off. Hidden from everybody before it is dropped, because a bar let go of
        // without being hidden stays on the screen of whoever was looking at it until they reconnect.
        bars.entrySet().removeIf(held -> {
            if (wanted.contains(held.getKey())) {
                return false;
            }
            hide(held.getValue());
            return true;
        });
        // And a bar somebody else is still owed comes off the screens of the people who are not.
        for (Map.Entry<String, Set<UUID>> before : viewers.entrySet()) {
            BossBar bar = bars.get(before.getKey());
            if (bar == null) {
                continue;
            }
            Set<UUID> still = shown.getOrDefault(before.getKey(), Set.of());
            for (UUID who : before.getValue()) {
                Player gone = still.contains(who) ? null : server.getPlayer(who);
                if (gone != null) {
                    gone.hideBossBar(bar);
                }
            }
        }
        viewers = shown;
    }

    /** Take every bar off every screen, which shutting down and turning the setting off both do. */
    public void hideEverything() {
        bars.values().forEach(this::hide);
        bars.clear();
        viewers = new HashMap<>();
    }

    /** How many bars are on screens right now, which the doctor reports. */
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
                Text.placeholder("phase", phase.id()),
                Text.placeholder("left", readable(contest.schedule().phaseLeftAt(now)))));
        bar.color(how.colour());
        bar.overlay(how.overlay());
        // Worked out from the clock on every pass. Nothing is decremented, so a lag spike, a restart and a
        // slow tick loop all leave the bar exactly where the clock says it should be.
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

    /**
     * A length of time somebody can read at a glance.
     *
     * <p>Two parts at most, because a bar is read while walking. Three days and four hours is what somebody
     * wants; three days, four hours, nine minutes and two seconds is a number they stop to parse.
     */
    static String readable(Duration left) {
        long days = left.toDays();
        long hours = left.toHours() % 24;
        long minutes = left.toMinutes() % 60;
        long seconds = left.toSeconds() % 60;
        if (days > 0) {
            return days + "d " + hours + "h";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m";
        }
        if (minutes > 0) {
            return minutes + "m " + seconds + "s";
        }
        return seconds + "s";
    }
}
