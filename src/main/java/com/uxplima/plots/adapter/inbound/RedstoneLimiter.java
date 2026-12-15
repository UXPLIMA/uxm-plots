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

@NullMarked
public final class RedstoneLimiter {

    private static final Duration WINDOW = Duration.ofSeconds(1L);

    private final Supplier<PluginSettings.Redstone> settings;

    private final java.util.function.Consumer<PlotId> notice;

    private final Logger logger;
    private final java.time.Clock clock;
    private final Map<PlotId, Window> windows = new ConcurrentHashMap<>();

    public RedstoneLimiter(Supplier<PluginSettings.Redstone> settings, Logger logger) {
        this(settings, plot -> {}, logger, java.time.Clock.systemUTC());
    }

    public RedstoneLimiter(Supplier<PluginSettings.Redstone> settings, Logger logger, java.time.Clock clock) {
        this(settings, plot -> {}, logger, clock);
    }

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

    private static final class Window {
        private final AtomicInteger changes = new AtomicInteger();
        private volatile Instant startedAt;
        private volatile Instant pausedUntil = Instant.EPOCH;

        Window(Instant startedAt) {
            this.startedAt = startedAt;
        }
    }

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
        notice.accept(plot);
        return false;
    }

    public boolean isPaused(PlotId plot) {
        Window window = windows.get(Objects.requireNonNull(plot, "plot"));
        return window != null && window.pausedUntil.isAfter(clock.instant());
    }

    public boolean release(PlotId plot) {
        Window was = windows.remove(Objects.requireNonNull(plot, "plot"));
        return was != null && was.pausedUntil.isAfter(clock.instant());
    }

    public int watching() {
        return windows.size();
    }

    public void forgetIdle() {
        Instant now = clock.instant();
        Instant cutoff = now.minus(WINDOW.multipliedBy(60L));
        windows.entrySet()
                .removeIf(entry -> entry.getValue().startedAt.isBefore(cutoff)
                        && !entry.getValue().pausedUntil.isAfter(now));
    }
}
