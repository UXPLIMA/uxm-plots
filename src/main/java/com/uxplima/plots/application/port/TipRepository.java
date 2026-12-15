package com.uxplima.plots.application.port;

import java.util.List;

import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface TipRepository {

    List<Money> of(PlotId plot);

    void add(PlotId plot, Money amount);

    void forget(PlotId plot);
}
