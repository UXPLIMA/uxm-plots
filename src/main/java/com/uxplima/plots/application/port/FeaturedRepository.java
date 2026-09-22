package com.uxplima.plots.application.port;

import java.util.List;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.Featured;
import com.uxplima.plots.domain.gallery.Showcase;
import org.jspecify.annotations.NullMarked;

/**
 * What is in the gallery's two rows.
 *
 * <p>Small and read on every draw, so it is kept whole rather than queried. A server whose staff have
 * pinned nine builds and whose players have paid for nine more is holding eighteen short rows.
 *
 * <p>It answers what was written down. Whether a row is still showing is the clock's answer and not this
 * one's: a query that filtered by time would be one more place that decides when a sponsorship ends.
 */
@NullMarked
public interface FeaturedRepository {

    /** Everything ever put in a row, whether or not it is still showing. */
    List<Featured> all();

    /** Put a build in a row, replacing whatever that build had in that row before. */
    void put(Featured featured);

    /** Take a build out of a row. */
    void take(PlotId plot, Showcase row);
}
