package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestResult;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ContestResultRepository {

    List<ContestResult> of(String contest);

    boolean settled(String contest, java.time.Instant since);

    Optional<ContestResult> honourOf(PlotId plot);

    List<ContestResult> placesOf(PlotId plot);

    void save(List<ContestResult> places);
}
