package com.uxplima.plots.application;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.jspecify.annotations.NullMarked;

/**
 * What each plot has won, worked out once and then read.
 *
 * <p><b>One walk over the archive, and everything that wants an honour reads a map.</b> The archive grows
 * for ever: it is every build every contest has ever kept, and nothing deletes from it on purpose. A
 * hologram line asking it a question is a walk over the whole of that, for every plot near every player,
 * several times a second. That is the shape of the defect this exists to make impossible, and it is the
 * same reason the boards are a snapshot rather than a sort.
 *
 * <p>Rebuilt on the same timer the boards are, because it is the same walk and the same answer: a contest
 * that closed a minute ago can be a minute late on a sign.
 *
 * <p>A place the operator has not priced is not an honour. Entering is not an honour either, and a plot
 * that has entered forty contests and placed in none has won nothing.
 */
@NullMarked
public final class PlotHonours {

    /**
     * What one plot has won.
     *
     * @param places how many contests it has taken an honoured place in
     * @param best the best place it has taken, or zero when it has taken none
     * @param points what those places are worth on the board, by the operator's own list
     */
    @NullMarked
    public record Honour(int places, int best, int points) {

        /** A plot that has won nothing, which is almost every plot. */
        public static final Honour NONE = new Honour(0, 0, 0);

        /** Whether there is anything to draw. */
        public boolean any() {
            return places > 0;
        }
    }

    private final Supplier<List<ArchivedBuild>> archive;
    private final Supplier<List<Integer>> pointsPerPlace;

    /** The last walk. Replaced whole, so a reader never sees half of one. */
    private volatile Map<PlotId, Honour> won = Map.of();

    public PlotHonours(Supplier<List<ArchivedBuild>> archive, Supplier<List<Integer>> pointsPerPlace) {
        this.archive = Objects.requireNonNull(archive, "archive");
        this.pointsPerPlace = Objects.requireNonNull(pointsPerPlace, "pointsPerPlace");
    }

    /**
     * What one plot has won.
     *
     * <p>A map read and nothing else. This is what a hologram line calls, for every plot near every
     * player, and it must stay that way.
     */
    public Honour of(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return won.getOrDefault(plot, Honour.NONE);
    }

    /** Walk the archive again. On a timer, on the async lane, beside the boards. */
    public void rebuild() {
        List<Integer> points = pointsPerPlace.get();
        Map<PlotId, Honour> found = new HashMap<>();
        for (ArchivedBuild build : archive.get()) {
            int worth = build.place() >= 1 && build.place() <= points.size() ? points.get(build.place() - 1) : 0;
            if (worth <= 0) {
                // A place the operator did not price. Not an honour, and counting it would make this a
                // board of who enters most.
                continue;
            }
            Honour before = found.getOrDefault(build.plot(), Honour.NONE);
            int best = before.best() == 0 ? build.place() : Math.min(before.best(), build.place());
            found.put(build.plot(), new Honour(before.places() + 1, best, before.points() + worth));
        }
        won = Map.copyOf(found);
    }

    /** How many plots have won anything, which the doctor reports. */
    public int honoured() {
        return won.size();
    }
}
