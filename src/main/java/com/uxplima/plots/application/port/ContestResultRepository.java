package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestResult;
import org.jspecify.annotations.NullMarked;

/**
 * How contests ended.
 *
 * <p>The only stored half of a contest, and the thing that makes settling one happen exactly once: a
 * contest that is closed and has no result here owes its ladder a payout, and one that has a result has
 * been paid. That survives a restart and a crash halfway through, and it needs no flag anywhere.
 */
@NullMarked
public interface ContestResultRepository {

    /** How one contest ended, best place first, or empty when it has not been settled. */
    List<ContestResult> of(String contest);

    /** Whether this contest has been settled at all. */
    boolean settled(String contest);

    /** The honour a plot wears, which is the best place it ever took. */
    Optional<ContestResult> honourOf(PlotId plot);

    /**
     * Every place this plot has ever taken, in no particular order.
     *
     * <p>All of them rather than the best, because a plot that came third in three contests has earned
     * three thirds. A level that counted only the best place would make the second contest worthless to
     * enter, which is the opposite of what a contest is for.
     */
    List<ContestResult> placesOf(PlotId plot);

    /** Write a whole result, which happens once per contest. */
    void save(List<ContestResult> places);
}
