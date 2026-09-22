package com.uxplima.plots.testing;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.bukkit.Location;
import org.bukkit.entity.Entity;

import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.scheduler.TaskHandle;

/**
 * A scheduler that runs everything at once, on the calling thread.
 *
 * <p>A test wants the order the plugin asked for, not the order a server would choose. Running a task where
 * it was scheduled makes the assertion follow the call, and a timer is held back so a test can tick it by
 * hand rather than wait for wall-clock time to pass.
 */
public final class DirectScheduler implements Scheduler {

    /** Every repeating task that was started, in the order it was started. */
    public final List<Consumer<TaskHandle>> timers = new ArrayList<>();

    /** How many tasks were handed over in total. */
    public int scheduled;

    /**
     * Whether a delayed task waits here instead of running at once.
     *
     * <p>Off by default, because most tests want the order the plugin asked for and nothing else. A test
     * of work that retries itself has to turn it on: a retry that runs inside the call that scheduled it
     * is not a retry, it is a stack overflow.
     */
    public boolean holdDelayedWork;

    /** Delayed tasks that have not been let go yet, oldest first. */
    public final List<Runnable> delayed = new ArrayList<>();

    /**
     * Every block a region was asked for, in the order it was asked for.
     *
     * <p>Kept because which region a piece of work is handed to is the whole of whether it is safe under
     * Folia, and a test that only checks the work happened would pass on a plugin that did all of it on
     * one region. A real server would throw; this one would not.
     */
    public final List<Location> regions = new ArrayList<>();

    /** Let every delayed task that is waiting run, once each. */
    public void letDelayedWorkGo() {
        List<Runnable> waiting = List.copyOf(delayed);
        delayed.clear();
        for (Runnable task : waiting) {
            task.run();
        }
    }

    private TaskHandle runOrHold(Runnable task) {
        if (holdDelayedWork) {
            scheduled++;
            delayed.add(task);
            return handle();
        }
        return run(task);
    }

    /** Run every repeating task once. */
    public void tick() {
        for (Consumer<TaskHandle> timer : List.copyOf(timers)) {
            timer.accept(handle());
        }
    }

    @Override
    public TaskHandle global(Runnable task) {
        return run(task);
    }

    @Override
    public TaskHandle globalLater(Duration delay, Runnable task) {
        return runOrHold(task);
    }

    @Override
    public TaskHandle globalTimer(Duration delay, Duration period, Consumer<TaskHandle> task) {
        return timer(task);
    }

    @Override
    public TaskHandle region(Location location, Runnable task) {
        regions.add(location);
        return run(task);
    }

    @Override
    public TaskHandle regionLater(Location location, Duration delay, Runnable task) {
        regions.add(location);
        return runOrHold(task);
    }

    @Override
    public TaskHandle regionTimer(Location location, Duration delay, Duration period, Consumer<TaskHandle> task) {
        return timer(task);
    }

    @Override
    public TaskHandle entity(Entity entity, Runnable task) {
        return run(task);
    }

    @Override
    public TaskHandle entityLater(Entity entity, Duration delay, Runnable task) {
        return runOrHold(task);
    }

    @Override
    public TaskHandle entityTimer(Entity entity, Duration delay, Duration period, Consumer<TaskHandle> task) {
        return timer(task);
    }

    @Override
    public TaskHandle async(Runnable task) {
        return run(task);
    }

    @Override
    public TaskHandle asyncLater(Duration delay, Runnable task) {
        return runOrHold(task);
    }

    @Override
    public TaskHandle asyncTimer(Duration delay, Duration period, Consumer<TaskHandle> task) {
        return timer(task);
    }

    private TaskHandle run(Runnable task) {
        scheduled++;
        task.run();
        return handle();
    }

    private TaskHandle timer(Consumer<TaskHandle> task) {
        scheduled++;
        timers.add(task);
        return handle();
    }

    private static TaskHandle handle() {
        return new TaskHandle() {

            private boolean cancelled;

            @Override
            public void cancel() {
                cancelled = true;
            }

            @Override
            public boolean isCancelled() {
                return cancelled;
            }
        };
    }
}
