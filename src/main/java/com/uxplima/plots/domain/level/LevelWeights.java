package com.uxplima.plots.domain.level;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record LevelWeights(Map<String, Long> byName) {

    public static final String VOTE = "vote";

    public static final String VISIT = "visit";

    public static final String TIP = "tip";

    public static final String CONTEST_PLACE = "contest-place";

    public static final List<String> NAMES = List.of(VOTE, VISIT, TIP, CONTEST_PLACE);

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

    public long of(String name) {
        Objects.requireNonNull(name, "name");
        return byName.getOrDefault(name, 0L);
    }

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
