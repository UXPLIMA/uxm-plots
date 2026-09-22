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

/**
 * Generating a world ahead of its players, a few chunks at a time, and stopping when the server is busy.
 *
 * <p><b>The floor is asked before every batch and there is no way past it.</b> Generating a chunk is the
 * most expensive thing a server does, and a world that generates ahead is a server doing the expensive
 * thing while people are playing on it. A pre-generator that does not stop is a pre-generator that empties
 * a server, and the operator's report is that the plugin lags, not that the setting they turned on three
 * weeks ago is still running.
 *
 * <p><b>There is no fast mode.</b> Every plugin in this market ships a switch whose own documentation says
 * it may corrupt a world. A switch like that is not one we ship, and the floor cannot be written low enough
 * to be one either: {@link PregenPlan} will not hold a number below its own bound.
 *
 * <p><b>One number per world is written down and nothing else.</b> Which chunk that number means is
 * arithmetic, so a mark that is behind costs a few chunks that are already there and load in an instant,
 * and a mark that is lost costs a run that starts again rather than a world with a hole in it.
 */
@NullMarked
public final class GenerateAhead {

    /**
     * How many passes go by between writing the mark down.
     *
     * <p>Not a setting. It trades a disk write against how much of a run a crash costs, and the answer is
     * the same on every server: a few seconds of already generated chunks, which load in an instant.
     */
    private static final int MARK_EVERY = 20;

    private final PlotWorlds worlds;
    private final Chunks chunks;
    private final PregenMarks marks;
    private final DoubleSupplier ticksPerSecond;

    /** How far each world has got, held here so the mark is not read off a disk every pass. */
    private final Map<String, Long> done = new ConcurrentHashMap<>();

    /** How many passes since each world's mark was written down. */
    private final Map<String, Integer> sinceMarked = new ConcurrentHashMap<>();

    /** The worlds that stopped on the last pass because the server was under their floor. */
    private final Map<String, Boolean> waiting = new ConcurrentHashMap<>();

    /** The worlds a member of staff has stopped by hand, until they start them again or the server restarts. */
    private final Set<String> stopped = ConcurrentHashMap.newKeySet();

    /** What came of stopping or starting a world by hand. */
    @NullMarked
    public sealed interface Change {

        /** It will not be asked for another chunk until it is started again. */
        record Stopped(String world) implements Change {}

        /** It carries on from where it got to. */
        record Started(String world) implements Change {}

        /** There is no plot world by that name. */
        record NoSuchWorld(String world) implements Change {}

        /** Its file generates nothing ahead, so there is nothing to stop or start. */
        record Off(String world) implements Change {}
    }

    public GenerateAhead(PlotWorlds worlds, Chunks chunks, PregenMarks marks, DoubleSupplier ticksPerSecond) {
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.chunks = Objects.requireNonNull(chunks, "chunks");
        this.marks = Objects.requireNonNull(marks, "marks");
        this.ticksPerSecond = Objects.requireNonNull(ticksPerSecond, "ticksPerSecond");
    }

    /**
     * One pass over every world that generates ahead.
     *
     * <p>The floor is read once and compared for each world, because each world names its own. Nothing
     * below the comparison runs for a world the server is under the floor of.
     */
    public void tick() {
        double now = ticksPerSecond.getAsDouble();
        for (PlotWorldSpec world : worlds.all()) {
            PregenPlan plan = world.pregen();
            if (!plan.runs() || stopped.contains(world.world())) {
                continue;
            }
            if (now < plan.tpsFloor()) {
                // The floor. Nothing below this line runs while the server is under it, and there is no
                // branch around it: a batch is asked for here and nowhere else.
                waiting.put(world.world(), Boolean.TRUE);
                continue;
            }
            waiting.put(world.world(), Boolean.FALSE);
            batch(world, plan);
        }
    }

    /**
     * Stop a world by hand, or start it again.
     *
     * <p>For the evening a server needs every tick, without editing the world file and reloading. It lasts
     * until it is started again or the server restarts: the file is where the lasting answer lives, and a
     * stop that outlived a restart would be a setting nobody can see.
     */
    public Change stop(String world, boolean stopping) {
        Objects.requireNonNull(world, "world");
        // Read as a nullable rather than through Optional.get, which this class never calls: a get here is
        // what waiting on a chunk looks like, and the guard that keeps the fast mode out reads for it.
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

    /** Write down where every world has got to, which the shutdown does so a restart picks up here. */
    public void rest() {
        done.forEach(marks::remember);
        sinceMarked.clear();
    }

    /**
     * What the doctor says: how far each world has got, and whether it is waiting for the server.
     *
     * <p>Named one world at a time, because a server with two plot worlds generating ahead has two answers
     * and a count of chunks tells an operator nothing about which world is the slow one.
     */
    public List<String> progress() {
        List<String> said = new ArrayList<>();
        for (PlotWorldSpec world : worlds.all()) {
            if (!world.pregen().runs()) {
                continue;
            }
            Pregeneration walk = walkFor(world);
            long at = done.getOrDefault(world.world(), 0L);
            said.add(world.world() + " " + at + " of " + walk.total() + " chunks"
                    + (stopped.contains(world.world())
                            ? ", stopped by hand"
                            : Boolean.TRUE.equals(waiting.get(world.world())) ? ", waiting for the server" : ""));
        }
        return List.copyOf(said);
    }

    /** Ask for this world's next few chunks, and stop when the square is done. */
    private void batch(PlotWorldSpec world, PregenPlan plan) {
        Pregeneration walk = walkFor(world);
        // What we know we have done, or what the mark on the disk says when this is the first pass since
        // the server came up.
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

    /**
     * The walk this world takes, centred on its own origin.
     *
     * <p>The origin is where the grid starts, which is where the first plots are and therefore where the
     * players are. A square centred anywhere else would generate the empty side of the world first.
     */
    private static Pregeneration walkFor(PlotWorldSpec world) {
        return new Pregeneration(
                world.grid().originX() >> 4,
                world.grid().originZ() >> 4,
                world.pregen().radiusChunks());
    }
}
