package com.uxplima.plots.adapter.outbound.work;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.World;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.work.BlockCursor;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.slf4j.Logger;

public final class PlotWorkQueue {

    private static final Duration HELD_FOR = Duration.ofSeconds(1L);

    @FunctionalInterface
    public interface Headroom {
        boolean enough();
    }

    private final Scheduler scheduler;
    private final Supplier<Integer> budget;
    private final Headroom headroom;

    private final Consumer<PlotId> whenHeld;

    private final Logger logger;

    private final Map<PlotId, Deque<Job>> waiting = new ConcurrentHashMap<>();

    private final Map<PlotId, Job> running = new ConcurrentHashMap<>();

    public PlotWorkQueue(
            Scheduler scheduler,
            Supplier<Integer> budget,
            Headroom headroom,
            Consumer<PlotId> whenHeld,
            Logger logger) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.budget = Objects.requireNonNull(budget, "budget");
        this.headroom = Objects.requireNonNull(headroom, "headroom");
        this.whenHeld = Objects.requireNonNull(whenHeld, "whenHeld");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    private static final class Job {

        private final PlotId plot;
        private final World world;
        private final BlockTask task;
        private final BlockCursor cursor;
        private final Consumer<Outcome> whenDone;

        private long changed;

        private boolean held;

        Job(PlotId plot, World world, PlotBounds bounds, BlockTask task, Consumer<Outcome> whenDone) {
            this.plot = plot;
            this.world = world;
            this.task = task;
            this.cursor = new BlockCursor(bounds, task.lowestY(), task.highestY());
            this.whenDone = whenDone;
        }
    }

    public record Outcome(PlotId plot, long blocksLookedAt, long blocksChanged, boolean finished) {}

    public int submit(PlotId plot, World world, PlotBounds bounds, BlockTask task, Consumer<Outcome> whenDone) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(task, "task");
        Objects.requireNonNull(whenDone, "whenDone");

        Job job = new Job(plot, world, bounds, task, whenDone);
        Deque<Job> queue = waiting.computeIfAbsent(plot, key -> new ArrayDeque<>());
        int depth;
        synchronized (queue) {
            queue.addLast(job);
            depth = queue.size() + (running.containsKey(plot) ? 1 : 0);
        }
        startNextIfIdle(plot);
        return depth;
    }

    public boolean isBusy(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return running.containsKey(plot) || !queueOf(plot).isEmpty();
    }

    public int busyPlots() {
        return running.size();
    }

    private Deque<Job> queueOf(PlotId plot) {
        return waiting.getOrDefault(plot, new ArrayDeque<>());
    }

    private void startNextIfIdle(PlotId plot) {
        if (running.containsKey(plot)) {
            return;
        }
        Deque<Job> queue = waiting.get(plot);
        if (queue == null) {
            return;
        }
        Job next;
        synchronized (queue) {
            next = queue.pollFirst();
        }
        if (next == null) {
            return;
        }
        running.put(plot, next);
        scheduleNextBatch(next);
    }

    private void scheduleNextBatch(Job job) {
        Location at = new Location(job.world, job.cursor.x(), job.cursor.y(), job.cursor.z());
        if (!headroom.enough()) {
            holdBack(job, at);
            return;
        }
        job.held = false;
        scheduler.region(at, () -> runBatch(job));
    }

    private void holdBack(Job job, Location at) {
        if (!job.held) {
            job.held = true;
            whenHeld.accept(job.plot);
        }
        scheduler.regionLater(at, HELD_FOR, () -> scheduleNextBatch(job));
    }

    private void runBatch(Job job) {
        int allowed = Math.max(1, budget.get());
        int chunkX = job.cursor.chunkX();
        int chunkZ = job.cursor.chunkZ();
        try {
            for (int done = 0; done < allowed && !job.cursor.finished(); done++) {
                if (job.cursor.chunkX() != chunkX || job.cursor.chunkZ() != chunkZ) {
                    break;
                }
                if (job.task.visit(job.world, job.cursor.x(), job.cursor.y(), job.cursor.z())) {
                    job.changed++;
                }
                job.cursor.step();
            }
        } catch (RuntimeException failed) {
            logger.warn("event=plot_work_failed plot={} at={}", job.plot, job.cursor.done(), failed);
            finish(job, false);
            return;
        }
        if (job.cursor.finished()) {
            finish(job, true);
            return;
        }
        scheduleNextBatch(job);
    }

    private void finish(Job job, boolean finished) {
        running.remove(job.plot);
        try {
            job.whenDone.accept(new Outcome(job.plot, job.cursor.done(), job.changed, finished));
        } finally {
            startNextIfIdle(job.plot);
        }
    }
}
