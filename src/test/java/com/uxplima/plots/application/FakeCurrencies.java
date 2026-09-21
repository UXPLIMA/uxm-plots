package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;

/** The ways to pay a test offers, in the order it wrote them. The first is the preferred one. */
final class FakeCurrencies implements Currencies {

    private final List<Currency> held = new ArrayList<>();

    FakeCurrencies(Currency... offered) {
        held.addAll(List.of(offered));
    }

    @Override
    public Optional<Currency> find(CurrencyId id) {
        return held.stream().filter(currency -> currency.id().equals(id)).findFirst();
    }

    @Override
    public Optional<Currency> preferred() {
        return held.isEmpty() ? Optional.empty() : Optional.of(held.get(0));
    }
}
