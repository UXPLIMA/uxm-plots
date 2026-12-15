package com.uxplima.plots.domain.archive;

import java.util.Locale;
import java.util.Objects;

import com.uxplima.plots.domain.contest.ArchivedBuild;

public record HallQuery(String contest, String search, boolean placesOnly, HallSort sort) {

    public static final HallQuery EVERYTHING = new HallQuery("", "", false, HallSort.DEFAULT);

    private static final int FIRST = 1;

    public HallQuery {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(search, "search");
        Objects.requireNonNull(sort, "sort");
        contest = contest.trim();
        search = search.trim();
    }

    public HallQuery inContest(String id) {
        return new HallQuery(id, search, placesOnly, sort);
    }

    public HallQuery searchingFor(String words) {
        return new HallQuery(contest, words, placesOnly, sort);
    }

    public HallQuery winnersOnly(boolean only) {
        return new HallQuery(contest, search, only, sort);
    }

    public HallQuery sortedBy(HallSort order) {
        return new HallQuery(contest, search, placesOnly, order);
    }

    public boolean matches(ArchivedBuild build) {
        Objects.requireNonNull(build, "build");
        if (!contest.isEmpty() && !contest.equalsIgnoreCase(build.contest())) {
            return false;
        }
        if (placesOnly && build.place() != FIRST) {
            return false;
        }
        if (search.isEmpty()) {
            return true;
        }
        String wanted = search.toLowerCase(Locale.ROOT);
        String team = build.teamName() == null ? "" : build.teamName();
        return build.contestName().toLowerCase(Locale.ROOT).contains(wanted)
                || team.toLowerCase(Locale.ROOT).contains(wanted);
    }
}
