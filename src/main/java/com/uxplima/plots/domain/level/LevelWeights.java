package com.uxplima.plots.domain.level;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What a plot earns points for, and how much each is worth.
 *
 * <p>Four things, and every one of them is something somebody else did: a vote, a visit, a tip, a place in
 * a contest. Nothing a plot's own owner can do earns a point, which is the whole design. A level that could
 * be farmed by its owner is a level that says nothing about the build.
 *
 * <p>The weights are the operator's, and a weight of zero turns one off. A server that thinks visits are
 * noise writes zero and the ladder is climbed by votes and contests alone.
 *
 * <p>Held as a map rather than four fields so the file, the code and the guard that checks them can all
 * walk the same list. Four fields would be four places to forget one.
 */
public record LevelWeights(Map<String, Long> byName) {

    /** One point per person who rated the plot. */
    public static final String VOTE = "vote";

    /** One point per different person who has been there. */
    public static final String VISIT = "visit";

    /** One point per whole unit tipped, whatever the currency. */
    public static final String TIP = "tip";

    /** One point per contest the plot has placed in, times how good the place was. */
    public static final String CONTEST_PLACE = "contest-place";

    /** Every name this plugin can earn a point for, in the order they are worth reading. */
    public static final List<String> NAMES = List.of(VOTE, VISIT, TIP, CONTEST_PLACE);

    /** What ships: a vote is worth ten visits, and a contest place is worth a great deal more. */
    public static final LevelWeights DEFAULT =
            new LevelWeights(Map.of(VOTE, 10L, VISIT, 1L, TIP, 1L, CONTEST_PLACE, 250L));

    public LevelWeights {
        Objects.requireNonNull(byName, "byName");
        Map<String, Long> checked = new LinkedHashMap<>();
        for (String name : NAMES) {
            long weight = byName.getOrDefault(name, 0L);
            if (weight < 0L) {
                throw new IllegalArgumentException("a level weight cannot be " + weight + " for " + name);
            }
            checked.put(name, weight);
        }
        byName = Map.copyOf(checked);
    }

    /** What one of {@code name} is worth, which is nothing when the operator turned it off. */
    public long of(String name) {
        Objects.requireNonNull(name, "name");
        return byName.getOrDefault(name, 0L);
    }

    /**
     * What a plot has earned altogether.
     *
     * <p>A contest place is worth more the better it was: first place counts for the full weight, second
     * for half, third for a third. A ladder that paid every place the same would make turning up worth as
     * much as winning.
     *
     * @param places the places this plot has taken, each counting from one
     */
    public long pointsFor(int votes, int visitors, long tipped, List<Integer> places) {
        Objects.requireNonNull(places, "places");
        long total = of(VOTE) * votes + of(VISIT) * visitors + of(TIP) * Math.max(0L, tipped);
        for (int place : places) {
            if (place >= 1) {
                total += of(CONTEST_PLACE) / place;
            }
        }
        return total;
    }
}
