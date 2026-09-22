package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.merge.Merged;
import org.jspecify.annotations.NullMarked;

/**
 * Which plots are held as one.
 *
 * <p>The lookup that matters is {@link #groupHolding}, and it is asked every time anybody asks about a plot
 * at all. It has to be a map read.
 */
@NullMarked
public interface MergeRepository {

    /** Every group, which the doctor counts and staff read. */
    List<Merged> all();

    /** The group holding one plot, whether it is the root or not. */
    Optional<Merged> groupHolding(PlotId plot);

    /** Write a group, whether it is new or has grown. */
    void save(Merged merged);

    /** Break a group up, which is the one thing that ever removes one. */
    void remove(PlotId root);
}
