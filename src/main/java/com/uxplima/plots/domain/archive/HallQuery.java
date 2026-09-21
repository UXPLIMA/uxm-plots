package com.uxplima.plots.domain.archive;

import java.util.Locale;
import java.util.Objects;

import com.uxplima.plots.domain.contest.ArchivedBuild;

/**
 * What somebody is asking a hall of fame for.
 *
 * @param contest only this contest, or empty for every one the server has ever run
 * @param search a part of the contest's name or the team's, or empty for no such filter
 * @param placesOnly only the winner of each contest, which is what a wall of firsts is
 * @param sort the order to read it in
 */
public record HallQuery(String contest, String search, boolean placesOnly, HallSort sort) {

    /** Every build the server has ever kept, newest first. */
    public static final HallQuery EVERYTHING = new HallQuery("", "", false, HallSort.DEFAULT);

    /** What {@code placesOnly} means by a winner. */
    private static final int FIRST = 1;

    public HallQuery {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(search, "search");
        Objects.requireNonNull(sort, "sort");
        contest = contest.trim();
        search = search.trim();
    }

    /** The same query, about one contest. */
    public HallQuery inContest(String id) {
        return new HallQuery(id, search, placesOnly, sort);
    }

    /** The same query, looking for a word. */
    public HallQuery searchingFor(String words) {
        return new HallQuery(contest, words, placesOnly, sort);
    }

    /** The same query, winners only or everybody. */
    public HallQuery winnersOnly(boolean only) {
        return new HallQuery(contest, search, only, sort);
    }

    /** The same query, read in another order. */
    public HallQuery sortedBy(HallSort order) {
        return new HallQuery(contest, search, placesOnly, order);
    }

    /**
     * Whether this build is one of the ones asked for.
     *
     * <p>The search reads the contest's name and the team's, and neither is a player's name: a name
     * changes, and a hall of fame that matched the name somebody has today would stop finding last year's
     * winner the day they renamed themselves. Whoever draws the row turns the ids into names.
     */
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
