package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.uxplima.plots.application.port.TipRepository;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;

/** What a plot has been tipped, in a map, adding per currency the way the real one does. */
final class FakeTipRepository implements TipRepository {

    private final Map<PlotId, Map<CurrencyId, Money>> rows = new LinkedHashMap<>();

    /** Which plots were told to forget, so a test can prove abandoning reaches here. */
    final List<PlotId> forgotten = new ArrayList<>();

    @Override
    public List<Money> of(PlotId plot) {
        List<Money> held = new ArrayList<>(rows.getOrDefault(plot, Map.of()).values());
        held.sort(Comparator.naturalOrder());
        return List.copyOf(held);
    }

    @Override
    public void add(PlotId plot, Money amount) {
        rows.computeIfAbsent(plot, key -> new LinkedHashMap<>()).merge(amount.currency(), amount, Money::plus);
    }

    @Override
    public void forget(PlotId plot) {
        forgotten.add(plot);
        rows.remove(plot);
    }
}
