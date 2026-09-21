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
}
