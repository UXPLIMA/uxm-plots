package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Rating;
import org.jspecify.annotations.NullMarked;

/**
 * Where opinions of plots are kept.
 *
 * <p>One row per player per plot. A second vote from the same player replaces the first rather than adding
 * to it, which is what makes an average mean anything.
 */
@NullMarked
public interface RatingRepository {

    /** What one player said about one plot, when they have said anything. */
    Optional<Rating> find(PlotId plot, UUID voter);

    /** Everything anybody said about one plot. */
    List<Rating> of(PlotId plot);

    /** Write a rating, replacing whatever that player said before. */
    void save(Rating rating);

    /** Take every rating of a plot away, which abandoning one does. */
    void forget(PlotId plot);
}
