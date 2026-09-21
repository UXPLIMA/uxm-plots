package com.uxplima.plots.domain.level;

/**
 * How many points each level of a plot costs.
 *
 * <p>A base and a growth rather than a list of numbers. An operator who wants twenty levels does not want
 * to write twenty numbers and keep them in order, and one who wants a hundred certainly does not. Two
 * numbers and a cap say the same thing and cannot be written out of order.
 *
 * <p>The cost of level {@code n} is {@code base * growth^(n-1)}, rounded. At a growth of 1 the levels are
 * evenly spaced, which is what a server that wants a simple ladder writes. Above 1 they stretch, which is
 * what stops the top of the ladder being reached in a week.
 *
 * @param base what the first level costs
 * @param growth how much more each level costs than the one below it
 * @param highest the last level there is, so a plot cannot climb for ever
 */
public record LevelCurve(long base, double growth, int highest) {

    /** What ships: ten levels, each half again as expensive as the last. */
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

    /** What level {@code level} costs on its own, not counting the ones below it. */
    public long costOf(int level) {
        if (level < 1 || level > highest) {
            throw new IllegalArgumentException("there is no level " + level + " on this curve");
        }
        return Math.round(base * Math.pow(growth, level - 1));
    }

    /**
     * How many points it takes to have reached {@code level} at all.
     *
     * <p>Every level below it added up, so a plot at level three has paid for one, two and three. Level one
     * is free: a plot that exists is at level one, and a curve where it was not would leave every new plot
     * at a level nobody wrote a word for.
     */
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

    /** Which level {@code points} reaches, which is never under one and never over the highest. */
    public int levelAt(long points) {
        int level = 1;
        while (level < highest && points >= totalFor(level + 1)) {
            level++;
        }
        return level;
    }
}
