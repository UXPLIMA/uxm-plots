package com.uxplima.plots.application.port;

import java.util.Optional;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.merge.Merged;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface MergeRepository {

    Optional<Merged> groupHolding(PlotId plot);

    void save(Merged merged);

    void remove(PlotId root);
}
