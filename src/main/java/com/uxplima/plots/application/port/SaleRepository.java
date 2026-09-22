package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForSale;
import org.jspecify.annotations.NullMarked;

/** Which plots are up for sale, and for how much. */
@NullMarked
public interface SaleRepository {

    /** Every plot on the market, newest sign first, which is what a browse reads. */
    List<ForSale> all();

    /** What one plot is up for, when it is up for anything. */
    Optional<ForSale> of(PlotId plot);

    /** Put a sign up, or change the price on one that is already there. */
    void save(ForSale sale);

    /**
     * Take a sign down.
     *
     * <p>The only thing in this plugin that deletes a row about a plot and is right to. A sign is not part
     * of a plot's history: it is a thing its owner said this week, and taking it down is the whole of what
     * cancelling means.
     */
    void remove(PlotId plot);
}
