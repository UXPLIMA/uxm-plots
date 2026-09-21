package com.uxplima.plots.domain.level;

import java.util.Objects;
import java.util.OptionalLong;

/**
 * Where one plot has got to.
 *
 * <p>Worked out from what the plot has earned rather than stored, for the reason nothing else in this
 * plugin is stored: a level in a column is wrong the moment somebody votes, and keeping it right needs a
 * sweep over every plot on the server.
 *
 * <p>It can fall, and that is left as it is rather than papered over with a high water mark. The only thing
 * that can take points away is somebody changing a rating they already gave, which moves a plot by a point
 * or two; a plot that was only at its level because of one five is a plot that was not at that level. A
 * stored best-ever would be a second number that disagrees with the first.
 *
 * @param level which level, from one
 * @param points what the plot has earned altogether
 * @param curve the ladder it is climbing
 */
public record PlotLevel(int level, long points, LevelCurve curve) {

    public PlotLevel {
        Objects.requireNonNull(curve, "curve");
        if (level < 1) {
            throw new IllegalArgumentException("a plot cannot be at level " + level);
        }
        if (points < 0L) {
            throw new IllegalArgumentException("a plot cannot have earned " + points + " points");
        }
    }

    /** Where a plot with these points has got to. */
    public static PlotLevel of(long points, LevelCurve curve) {
        Objects.requireNonNull(curve, "curve");
        return new PlotLevel(curve.levelAt(Math.max(0L, points)), Math.max(0L, points), curve);
    }

    /** Whether there is anywhere left to climb. */
    public boolean isHighest() {
        return level >= curve.highest();
    }

    /** How many points the next level needs altogether, or nothing at the top. */
    public OptionalLong nextAt() {
        return isHighest() ? OptionalLong.empty() : OptionalLong.of(curve.totalFor(level + 1));
    }

    /** How many more points it needs, or nothing at the top. */
    public OptionalLong toGo() {
        return isHighest() ? OptionalLong.empty() : OptionalLong.of(Math.max(0L, curve.totalFor(level + 1) - points));
    }

    /**
     * How far through this level the plot is, from zero to one.
     *
     * <p>One at the top, because a bar that sat empty for ever once a plot had finished climbing would read
     * as a plot that had lost something.
     */
    public double progress() {
        if (isHighest()) {
            return 1.0d;
        }
        long from = curve.totalFor(level);
        long to = curve.totalFor(level + 1);
        if (to <= from) {
            return 1.0d;
        }
        return Math.min(1.0d, Math.max(0.0d, (double) (points - from) / (to - from)));
    }
}
