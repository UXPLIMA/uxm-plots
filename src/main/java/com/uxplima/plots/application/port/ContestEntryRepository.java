package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;
import org.jspecify.annotations.NullMarked;

/**
 * The builds entered into contests.
 *
 * <p>Kept apart from the contest files on purpose. A file is what was asked for and an entry is what
 * happened, and an operator who deletes last month's contest file must not thereby delete the record of
 * who won it.
 */
@NullMarked
public interface ContestEntryRepository {

    /** Every entry in one contest, oldest first. */
    List<ContestEntry> of(String contest);

    /** The entry {@code player} is behind in one contest, when they are in it. */
    Optional<ContestEntry> entryOf(String contest, UUID player);

    /** Whether this plot is entered in any contest that is still running. */
    Optional<ContestEntry> entryOn(PlotId plot);

    /** Write an entry, whether it is new or changed. */
    void save(ContestEntry entry);

    /** Take one entry out. */
    void remove(String contest, PlotId plot);

    /**
     * Take every entry of a contest out, which the end of a run does.
     *
     * <p>A contest that repeats is one file read again and again, so a run that is over has to leave
     * nothing behind for the next one to find. Otherwise the same id carries last week's entries into
     * this week: the standing is last week's builds, the capacity is already full, everybody who entered
     * once is told they have entered again, and the plots of a pool that hands its ground back are handed
     * back a second time.
     *
     * <p>The result is what survives, which is the only stored half of a contest anyway. An entry is the
     * working state of one run and the run is over.
     */
    void forget(String contest);
}
