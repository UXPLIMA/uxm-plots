package com.uxplima.plots.domain.contest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;

public record Pot(Map<CurrencyId, Money> byCurrency) {

    public static final Pot EMPTY = new Pot(Map.of());

    public Pot {
        Objects.requireNonNull(byCurrency, "byCurrency");
        byCurrency = Map.copyOf(byCurrency);
    }

    public Money of(CurrencyId currency) {
        Objects.requireNonNull(currency, "currency");
        return byCurrency.getOrDefault(currency, Money.zero(currency));
    }

    public List<Money> all() {
        return List.copyOf(byCurrency.values());
    }

    public boolean isEmpty() {
        return byCurrency.values().stream().allMatch(Money::isZero);
    }

    public Pot plus(Money amount) {
        Objects.requireNonNull(amount, "amount");
        Map<CurrencyId, Money> added = new LinkedHashMap<>(byCurrency);
        added.merge(amount.currency(), amount, Money::plus);
        return new Pot(added);
    }

    public Money shareOf(CurrencyId currency, double share, int among) {
        Objects.requireNonNull(currency, "currency");
        if (among < 1) {
            throw new IllegalArgumentException("a share is divided among at least one person, got " + among);
        }
        if (share <= 0.0d) {
            return Money.zero(currency);
        }
        BigDecimal whole = of(currency).amount();
        return new Money(
                currency,
                whole.multiply(BigDecimal.valueOf(share))
                        .divide(BigDecimal.valueOf(among), Money.PLACES, RoundingMode.DOWN));
    }
}
