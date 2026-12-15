package com.uxplima.plots.adapter.outbound.currency;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;

final class Balances {

    private Balances() {}

    static Money spendable(CurrencyId id, double answered) {
        if (!Double.isFinite(answered) || answered <= 0.0d) {
            return Money.zero(id);
        }
        return new Money(id, BigDecimal.valueOf(answered).setScale(Money.PLACES, RoundingMode.DOWN));
    }
}
