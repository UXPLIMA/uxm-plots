package com.uxplima.plots.application;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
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
 *
 * <p><b>And an honour is worn by the winner's plot, which stops being the winner's plot.</b> Requirement
 * fifty eight says the winner's plot carries it for ever, and the archive is keyed by plot: a square on a
 * grid, which the next player to claim it gets the same id of. Somebody who won a contest, gave the plot
 * back and let a stranger claim it was handing over a medal with it. The stranger's hologram said the
 * build had won, their info said the build had won, and the build was gone.
 *
 * <p>So a build is worn while one of the people who made it still holds the ground. The archive is not
 * touched: the hall of fame still lists the build under its real builders for ever, which is the half of
 * requirement fifty eight that "for ever" is about. This is the other half, and a plot is the winner's
 * plot only while it is theirs.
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

    /**
     * Who holds a plot now, or nobody.
     *
     * <p>A function rather than the store, because this class is one walk and a map and has no business
     * knowing what a repository is. It is read once per archived build on the timer, off a store that is
     * already in memory, which is the same cost as the walk it is inside.
     */
    private final Function<PlotId, Optional<UUID>> heldBy;

    /** The last walk. Replaced whole, so a reader never sees half of one. */
    private volatile Map<PlotId, Honour> won = Map.of();

    public PlotHonours(
            Supplier<List<ArchivedBuild>> archive,
            Supplier<List<Integer>> pointsPerPlace,
            Function<PlotId, Optional<UUID>> heldBy) {
        this.archive = Objects.requireNonNull(archive, "archive");
        this.pointsPerPlace = Objects.requireNonNull(pointsPerPlace, "pointsPerPlace");
        this.heldBy = Objects.requireNonNull(heldBy, "heldBy");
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
            if (!stillTheirs(build)) {
                // The square changed hands. A plot given back and claimed by somebody else is the same id
                // and a different holding, and the build that won is not there any more.
                continue;
            }
            Honour before = found.getOrDefault(build.plot(), Honour.NONE);
            int best = before.best() == 0 ? build.place() : Math.min(before.best(), build.place());
            found.put(build.plot(), new Honour(before.places() + 1, best, before.points() + worth));
        }
        won = Map.copyOf(found);
    }

    /**
     * Whether the ground this build won on is still held by one of the people who made it.
     *
     * <p>Unclaimed is not theirs: a plot nobody owns wears nothing, and a hologram over bare ground
     * saying a contest was won there is the clearest version of this being wrong.
     */
    private boolean stillTheirs(ArchivedBuild build) {
        return heldBy.apply(build.plot()).filter(build.builders()::contains).isPresent();
    }

    /** How many plots have won anything, which the doctor reports. */
    public int honoured() {
        return won.size();
    }
}
