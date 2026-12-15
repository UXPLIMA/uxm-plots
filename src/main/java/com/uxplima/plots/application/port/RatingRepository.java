package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Rating;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface RatingRepository {

    Optional<Rating> find(PlotId plot, UUID voter);

    List<Rating> of(PlotId plot);

    void save(Rating rating);

    void forget(PlotId plot);
}
