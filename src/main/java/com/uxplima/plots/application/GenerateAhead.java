package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleSupplier;

import com.uxplima.plots.application.port.Chunks;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.application.port.PregenMarks;
import com.uxplima.plots.domain.work.Pregeneration;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.PregenPlan;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class GenerateAhead {

    private static final int MARK_EVERY = 20;

    private final PlotWorlds worlds;
    private final Chunks chunks;
    private final PregenMarks marks;
    private final DoubleSupplier ticksPerSecond;

    private final Map<String, Long> done = new ConcurrentHashMap<>();

    private final Map<String, Integer> sinceMarked = new ConcurrentHashMap<>();

    private final Map<String, Boolean> waiting = new ConcurrentHashMap<>();

    private final Set<String> stopped = ConcurrentHashMap.newKeySet();

    @NullMarked
    public sealed interface Change {

        record Stopped(String world) implements Change {}

        record Started(String world) implements Change {}

        record NoSuchWorld(String world) implements Change {}

        record Off(String world) implements Change {}
    }

    public GenerateAhead(PlotWorlds worlds, Chunks chunks, PregenMarks marks, DoubleSupplier ticksPerSecond) {
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.chunks = Objects.requireNonNull(chunks, "chunks");
        this.marks = Objects.requireNonNull(marks, "marks");
        this.ticksPerSecond = Objects.requireNonNull(ticksPerSecond, "ticksPerSecond");
    }

    public void tick() {
        double now = ticksPerSecond.getAsDouble();
        for (PlotWorldSpec world : worlds.all()) {
            PregenPlan plan = world.pregen();
            if (!plan.runs() || stopped.contains(world.world())) {
                continue;
            }
            if (now < plan.tpsFloor()) {
                waiting.put(world.world(), Boolean.TRUE);
                continue;
            }
            waiting.put(world.world(), Boolean.FALSE);
            batch(world, plan);
        }
    }

    public Change stop(String world, boolean stopping) {
        Objects.requireNonNull(world, "world");
        PlotWorldSpec found = worlds.find(world).orElse(null);
        if (found == null) {
            return new Change.NoSuchWorld(world);
        }
        if (!found.pregen().runs()) {
            return new Change.Off(world);
        }
        if (stopping) {
            stopped.add(world);
            return new Change.Stopped(world);
        }
        stopped.remove(world);
        return new Change.Started(world);
    }

    public void rest() {
        done.forEach(marks::remember);
        sinceMarked.clear();
    }

    public record Progress(String world, long done, long total, boolean stopped, boolean waiting) {}

    public List<Progress> progress() {
        List<Progress> worldsAhead = new ArrayList<>();
        for (PlotWorldSpec world : worlds.all()) {
            if (world.pregen().runs()) {
                worldsAhead.add(new Progress(
                        world.world(),
                        done.getOrDefault(world.world(), 0L),
                        walkFor(world).total(),
                        stopped.contains(world.world()),
                        Boolean.TRUE.equals(waiting.get(world.world()))));
            }
        }
        return List.copyOf(worldsAhead);
    }

    private void batch(PlotWorldSpec world, PregenPlan plan) {
        Pregeneration walk = walkFor(world);
        Long known = done.get(world.world());
        long at = known != null ? known : marks.doneIn(world.world());
        for (int taken = 0; taken < plan.chunksPerBatch() && !walk.finished(at); taken++) {
            Pregeneration.ChunkAt chunk = walk.at(at);
            chunks.generate(world.world(), chunk.x(), chunk.z());
            at++;
        }
        done.put(world.world(), at);
        int passes = sinceMarked.merge(world.world(), 1, Integer::sum);
        if (passes >= MARK_EVERY) {
            marks.remember(world.world(), at);
            sinceMarked.put(world.world(), 0);
        }
    }

    private static Pregeneration walkFor(PlotWorldSpec world) {
        return new Pregeneration(
                world.grid().originX() >> 4,
                world.grid().originZ() >> 4,
                world.pregen().radiusChunks());
    }
}
