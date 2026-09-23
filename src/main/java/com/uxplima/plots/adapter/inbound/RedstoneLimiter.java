package com.uxplima.plots.adapter.inbound;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Counts how fast each plot's redstone is running, and switches off the one that is running away.
 *
 * <p>A lag machine on a creative server is almost never built on purpose. It is a clock somebody left
 * running, and it is invisible: the server gets slower over a week and there is nothing in any log that
 * names the plot. Counting per plot and pausing the plot that goes over finds it by name, which is the part
 * an operator cannot do for themselves.
 *
 * <p>The counter is a number and a second. When the second rolls over the count starts again, so a plot
 * that is busy in bursts is never punished for the burst before last. When the count goes over, that plot's
 * redstone is off until the pause runs out, and the console is told once with the plot's id.
 *
 * <p>It is called from whichever region owns the block, which is many threads at once, so the map and the
 * counters are the concurrent kind and the second is the wall clock rather than a tick.
 */
@NullMarked
public final class RedstoneLimiter {

    /** How long one counting window is. */
    private static final Duration WINDOW = Duration.ofSeconds(1L);

    private final Supplier<PluginSettings.Redstone> settings;

    /**
     * Told once, the moment a plot is switched off.
     *
     * <p>Once per pause and never once per blocked event. A lag machine is by definition firing hundreds
     * of redstone events a second, so a notice per event would be this plugin spamming every staff
     * member's chat harder than the machine is spamming the server: the protection becoming worse than
     * the thing it protects against.
     */
    private final java.util.function.Consumer<PlotId> notice;

    private final Logger logger;
    private final java.time.Clock clock;
    private final Map<PlotId, Window> windows = new ConcurrentHashMap<>();

    public RedstoneLimiter(Supplier<PluginSettings.Redstone> settings, Logger logger) {
        this(settings, plot -> {}, logger, java.time.Clock.systemUTC());
    }

    /**
     * The same, with the clock handed in.
     *
     * <p>A rate is a number over a length of time, and a test that had to sleep for the time would be a
     * test nobody runs. The clock is the seam; everything else is the same object.
     */
    public RedstoneLimiter(Supplier<PluginSettings.Redstone> settings, Logger logger, java.time.Clock clock) {
        this(settings, plot -> {}, logger, clock);
    }

    /** The whole of it: the rules, who to tell, where to write it down, and what the time is. */
    public RedstoneLimiter(
            Supplier<PluginSettings.Redstone> settings,
            java.util.function.Consumer<PlotId> notice,
            Logger logger,
            java.time.Clock clock) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.notice = Objects.requireNonNull(notice, "notice");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** One plot's count, and when its redstone comes back. */
    private static final class Window {
        private final AtomicInteger changes = new AtomicInteger();
        private volatile Instant startedAt;
        private volatile Instant pausedUntil = Instant.EPOCH;

        Window(Instant startedAt) {
            this.startedAt = startedAt;
        }
    }

    /**
     * Whether this change may happen.
     *
     * @return false when the plot has gone over and its redstone is paused
     */
    public boolean allow(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        PluginSettings.Redstone rules = settings.get();
        if (!rules.enabled()) {
            return true;
        }
        Instant now = clock.instant();
        Window window = windows.computeIfAbsent(plot, key -> new Window(now));
        if (window.pausedUntil.isAfter(now)) {
            return false;
        }
        if (window.startedAt.plus(WINDOW).isBefore(now)) {
            window.startedAt = now;
            window.changes.set(0);
        }
        if (window.changes.incrementAndGet() <= rules.changesPerSecond()) {
            return true;
        }
        window.pausedUntil = now.plus(rules.pause());
        logger.warn(
                "event=redstone_paused plot={} changes={} window=1s pause={}",
                plot,
                window.changes.get(),
                rules.pause());
        // Here and nowhere else in this method. Every path that reaches an already paused plot has
        // returned above, so this fires once when the plot is switched off and not once per event a lag
        // machine fires while it is off.
        notice.accept(plot);
        return false;
    }

    /** Whether a plot's redstone is paused right now, which the info page reads. */
    public boolean isPaused(PlotId plot) {
        Window window = windows.get(Objects.requireNonNull(plot, "plot"));
        return window != null && window.pausedUntil.isAfter(clock.instant());
    }

    /**
     * Let a plot go again, which an operator does after they have fixed what was running.
     *
     * @return whether it was switched off, so the member of staff who asked is told which it was
     */
    public boolean release(PlotId plot) {
        Window was = windows.remove(Objects.requireNonNull(plot, "plot"));
        return was != null && was.pausedUntil.isAfter(clock.instant());
    }

    /** How many plots are being counted, which the doctor reports. */
    public int watching() {
        return windows.size();
    }

    /**
     * Drop what has gone quiet.
     *
     * <p>A plot that has not changed a redstone block for a while needs no counter, and a server that has
     * run for a month would otherwise hold one for every plot anybody has ever wired. Called on a timer.
     */
    public void forgetIdle() {
        Instant now = clock.instant();
        Instant cutoff = now.minus(WINDOW.multipliedBy(60L));
        windows.entrySet()
                .removeIf(entry -> entry.getValue().startedAt.isBefore(cutoff)
                        && !entry.getValue().pausedUntil.isAfter(now));
    }
}
