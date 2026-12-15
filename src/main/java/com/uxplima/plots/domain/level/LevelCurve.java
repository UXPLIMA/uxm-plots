package com.uxplima.plots.domain.level;

public record LevelCurve(long base, double growth, int highest) {

    public static final LevelCurve DEFAULT = new LevelCurve(100L, 1.5d, 10);

    public LevelCurve {
        if (base < 1L) {
            throw new IllegalArgumentException("a level cannot cost " + base + " points");
        }
        if (growth < 1.0d) {
            throw new IllegalArgumentException("a level curve that shrinks would make the top the cheapest");
        }
        if (highest < 1) {
            throw new IllegalArgumentException("a curve has to have at least one level, got " + highest);
        }
    }

    public long costOf(int level) {
        if (level < 1 || level > highest) {
            throw new IllegalArgumentException("there is no level " + level + " on this curve");
        }
        return Math.round(base * Math.pow(growth, level - 1));
    }

    public long totalFor(int level) {
        if (level <= 1) {
            return 0L;
        }
        long total = 0L;
        for (int step = 1; step < Math.min(level, highest + 1); step++) {
            total += costOf(step);
        }
        return total;
    }

    public int levelAt(long points) {
        int level = 1;
        while (level < highest && points >= totalFor(level + 1)) {
            level++;
        }
        return level;
    }
}
