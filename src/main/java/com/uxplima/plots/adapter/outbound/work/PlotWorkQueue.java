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

    /**
     * How long a held job waits before asking again.
     *
     * <p>A second, because that is the scale the server's own tick average moves on. A shorter wait would
     * be a job asking a number that has not changed yet, and a longer one would leave a server that
     * recovered in half a second still holding work a player is waiting for.
     */
    private static final Duration HELD_FOR = Duration.ofSeconds(1L);

    /**
     * Whether the server has room for block work at this moment.
     *
     * <p>A seam rather than the tick rate itself. What counts as room is an operator's number and a
     * server's reading, and a queue that knew either would be a queue no test can hold under load.
     */
    @FunctionalInterface
    public interface Headroom {
        boolean enough();
    }

    private final Scheduler scheduler;
    private final Supplier<Integer> budget;
    private final Headroom headroom;

    /** Told once each time a job is held, so a player waiting is told why rather than left guessing. */
    private final Consumer<PlotId> whenHeld;

    private final Logger logger;

    /** What is waiting, per plot. Guarded by the queue itself, which every change holds. */
    private final Map<PlotId, Deque<Job>> waiting = new ConcurrentHashMap<>();

    /** What is running, per plot. */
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

    /** One piece of work, and where it has got to. */
    private static final class Job {

        private final PlotId plot;
        private final World world;
        private final BlockTask task;
        private final BlockCursor cursor;
        private final Consumer<Outcome> whenDone;

        /**
         * How many blocks this job has changed, over every batch.
         *
         * <p>On the job and not on the batch. It was counted per batch and handed to the finished line as
         * though it were the total, so every job that took more than one batch reported the last batch:
         * a reset of half a million blocks told the player it had changed four thousand.
         */
        private long changed;

        /** Whether the last look at the server said there was no room, so it is said once and not per try. */
        private boolean held;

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
        if (!headroom.enough()) {
            holdBack(job, at);
            return;
        }
        job.held = false;
        scheduler.region(at, () -> runBatch(job));
    }

    /**
     * Wait for the server, and say so the first time.
     *
     * <p>A plot reset is half a million blocks of work somebody asked for, and a server already behind is
     * a server that gets further behind for as long as it is pushed. The job keeps its place and its
     * cursor: nothing is cancelled and nothing is lost, which is why this is a wait rather than a refusal.
     *
     * <p>Said once per hold and not once per try. A server under load stays under load for seconds at a
     * time, and a line a second is the plugin adding to the noise it is trying to stay out of.
     */
    private void holdBack(Job job, Location at) {
        if (!job.held) {
            job.held = true;
            whenHeld.accept(job.plot);
        }
        scheduler.regionLater(at, HELD_FOR, () -> scheduleNextBatch(job));
    }

    private void runBatch(Job job) {
        int allowed = Math.max(1, budget.get());
        // The chunk the batch started in. The region was asked for that block and no other, so a batch
        // that wandered into the chunk next door would be writing blocks a different thread owns.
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
