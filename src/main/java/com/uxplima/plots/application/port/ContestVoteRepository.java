package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestVote;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ContestVoteRepository {

    List<ContestVote> on(String contest, PlotId plot);

    Optional<ContestVote> by(String contest, PlotId plot, UUID voter);

    List<ContestVote> castBy(UUID voter);

    List<PlotId> judgedBy(String contest, UUID voter);

    void save(ContestVote vote);

    void forget(String contest, PlotId plot);
}
