package com.uxplima.plots.adapter.outbound.work;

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

/**
 * Carries out a block plan over a plot, a budget of blocks at a time.
 *
 * <p>A reset of a sixty four block plot is about half a million blocks. Doing that in one go is a server
 * that stops for a second, and doing it on the wrong thread is a server that stops for good: under Folia a
 * block belongs to the region that owns it, and the region that owns the far corner of a plot is not always
 * the one that owns the near corner. So the work moves with the cursor, each batch scheduled on the region
 * that owns the block it is about to touch.
 *
 * <p>One job per plot at a time, and a second request waits behind the first rather than racing it. Two
 * resets running over one plot would interleave their batches and leave a plot that is half one and half
 * the other.
 *
 * <p>It does not know what it is carrying. Applying a plan writes and taking a snapshot reads, and both are
 * a {@link BlockTask}: the same walk, the same batches and the same regions, with one method that differs.
 */
public final class PlotWorkQueue {

    private final Scheduler scheduler;
    private final Supplier<Integer> budget;
    private final Logger logger;

    /** What is waiting, per plot. Guarded by the queue itself, which every change holds. */
    private final Map<PlotId, Deque<Job>> waiting = new ConcurrentHashMap<>();

    /** What is running, per plot. */
    private final Map<PlotId, Job> running = new ConcurrentHashMap<>();

    public PlotWorkQueue(Scheduler scheduler, Supplier<Integer> budget, Logger logger) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.budget = Objects.requireNonNull(budget, "budget");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** One piece of work, and where it has got to. */
    private static final class Job {

        private final PlotId plot;
        private final World world;
        private final BlockTask task;
        private final BlockCursor cursor;
        private final Consumer<Outcome> whenDone;

        Job(PlotId plot, World world, PlotBounds bounds, BlockTask task, Consumer<Outcome> whenDone) {
            this.plot = plot;
            this.world = world;
            this.task = task;
            this.cursor = new BlockCursor(bounds, task.lowestY(), task.highestY());
            this.whenDone = whenDone;
        }
    }

    /** How a piece of work ended. */
    public record Outcome(PlotId plot, long blocksLookedAt, long blocksChanged, boolean finished) {}

    /**
     * Put a plan in the queue for a plot.
     *
     * @return how many pieces of work that plot now has waiting, including the one that is running
     */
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

    /** Whether this plot is being worked on, which a command asks before it starts another. */
    public boolean isBusy(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return running.containsKey(plot) || !queueOf(plot).isEmpty();
    }

    /** How many plots are being worked on, which the doctor reports. */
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

    /**
     * Hand the next batch to the region that owns where the cursor is standing.
     *
     * <p>This is the part that makes the whole thing Folia safe. The cursor moves through the plot and the
     * work follows it, so no batch ever touches a block another thread owns.
     */
    private void scheduleNextBatch(Job job) {
        Location at = new Location(job.world, job.cursor.x(), job.cursor.y(), job.cursor.z());
        scheduler.region(at, () -> runBatch(job));
    }

    private void runBatch(Job job) {
        int allowed = Math.max(1, budget.get());
        long changed = 0;
        try {
            for (int done = 0; done < allowed && !job.cursor.finished(); done++) {
                if (job.task.visit(job.world, job.cursor.x(), job.cursor.y(), job.cursor.z())) {
                    changed++;
                }
                job.cursor.step();
            }
        } catch (RuntimeException failed) {
            logger.warn("event=plot_work_failed plot={} at={}", job.plot, job.cursor.done(), failed);
            finish(job, changed, false);
            return;
        }
        if (job.cursor.finished()) {
            finish(job, changed, true);
            return;
        }
        scheduleNextBatch(job);
    }

    private void finish(Job job, long changed, boolean finished) {
        running.remove(job.plot);
        try {
            job.whenDone.accept(new Outcome(job.plot, job.cursor.done(), changed, finished));
        } finally {
            startNextIfIdle(job.plot);
        }
    }
}
