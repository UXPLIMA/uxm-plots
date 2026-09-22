package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.uxplima.plots.application.port.SaleRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForSale;

/** The market in a list, one sign per plot the way the real one keeps it. */
final class FakeSaleRepository implements SaleRepository {

    private final List<ForSale> held = new ArrayList<>();

    @Override
    public List<ForSale> all() {
        return held.stream()
                .sorted(Comparator.comparing(ForSale::listedAt).reversed())
                .toList();
    }

    @Override
    public Optional<ForSale> of(PlotId plot) {
        return held.stream().filter(sale -> sale.plot().equals(plot)).findFirst();
    }

    @Override
    public void save(ForSale sale) {
        remove(sale.plot());
        held.add(sale);
    }

    @Override
    public void remove(PlotId plot) {
        held.removeIf(sale -> sale.plot().equals(plot));
    }

    /** How many signs are up, which the tests read. */
    int size() {
        return held.size();
    }
}
