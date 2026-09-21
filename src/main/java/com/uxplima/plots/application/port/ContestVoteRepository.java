package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestVote;
import org.jspecify.annotations.NullMarked;

/** What people have said about the entries in a contest. */
@NullMarked
public interface ContestVoteRepository {

    /** Every vote on one entry. */
    List<ContestVote> on(String contest, PlotId plot);

    /** What one person said about one entry, when they have said anything. */
    Optional<ContestVote> by(String contest, PlotId plot, UUID voter);

    /** Which entries of a contest this person has already judged. */
    List<PlotId> judgedBy(String contest, UUID voter);

    /** Write a vote, replacing whatever that person said before. */
    void save(ContestVote vote);

    /** Take every vote on one entry away, which withdrawing an entry does. */
    void forget(String contest, PlotId plot);
}
