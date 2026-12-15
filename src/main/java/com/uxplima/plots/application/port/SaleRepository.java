package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForSale;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface SaleRepository {

    List<ForSale> all();

    Optional<ForSale> of(PlotId plot);

    void save(ForSale sale);

    void remove(PlotId plot);
}
