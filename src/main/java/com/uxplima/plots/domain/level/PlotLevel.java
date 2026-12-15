package com.uxplima.plots.domain.level;

import java.util.Objects;
import java.util.OptionalLong;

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

    public static PlotLevel of(long points, LevelCurve curve) {
        Objects.requireNonNull(curve, "curve");
        return new PlotLevel(curve.levelAt(Math.max(0L, points)), Math.max(0L, points), curve);
    }

    public boolean isHighest() {
        return level >= curve.highest();
    }

    public OptionalLong nextAt() {
        return isHighest() ? OptionalLong.empty() : OptionalLong.of(curve.totalFor(level + 1));
    }

    public OptionalLong toGo() {
        return isHighest() ? OptionalLong.empty() : OptionalLong.of(Math.max(0L, curve.totalFor(level + 1) - points));
    }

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
