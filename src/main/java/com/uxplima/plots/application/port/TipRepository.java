package com.uxplima.plots.application.port;

import java.util.List;

import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * What visitors have tipped a plot.
 *
 * <p>Per currency and never added together, because there is no exchange rate here. A plot tipped a
 * hundred diamonds and one tipped a hundred coins are two facts.
 */
@NullMarked
public interface TipRepository {

    /** Everything this plot has been tipped, one amount per currency, largest first within a currency. */
    List<Money> of(PlotId plot);

    /** Add to what this plot has been tipped. */
    void add(PlotId plot, Money amount);

    /** Take every tip of a plot away, which abandoning one does. */
    void forget(PlotId plot);
}
