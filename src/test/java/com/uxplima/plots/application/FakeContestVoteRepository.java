package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.ContestVoteRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestVote;

/** Contest votes in a list, with one vote per voter per entry the way the real one keeps them. */
final class FakeContestVoteRepository implements ContestVoteRepository {

    private final List<ContestVote> rows = new ArrayList<>();

    @Override
    public List<ContestVote> on(String contest, PlotId plot) {
        return rows.stream()
                .filter(vote -> vote.contest().equals(contest) && vote.plot().equals(plot))
                .toList();
    }

    @Override
    public Optional<ContestVote> by(String contest, PlotId plot, UUID voter) {
        return on(contest, plot).stream()
                .filter(vote -> vote.voter().equals(voter))
                .findFirst();
    }

    @Override
    public List<ContestVote> castBy(UUID voter) {
        return rows.stream().filter(vote -> vote.voter().equals(voter)).toList();
    }

    @Override
    public List<PlotId> judgedBy(String contest, UUID voter) {
        return rows.stream()
                .filter(vote -> vote.contest().equals(contest) && vote.voter().equals(voter))
                .map(ContestVote::plot)
                .toList();
    }

    @Override
    public void save(ContestVote vote) {
        rows.removeIf(other -> other.contest().equals(vote.contest())
                && other.plot().equals(vote.plot())
                && other.voter().equals(vote.voter()));
        rows.add(vote);
    }

    @Override
    public void forget(String contest, PlotId plot) {
        rows.removeIf(vote -> vote.contest().equals(contest) && vote.plot().equals(plot));
    }
}
