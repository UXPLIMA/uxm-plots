package com.uxplima.plots.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record Money(CurrencyId currency, BigDecimal amount) implements Comparable<Money> {

    public static final int PLACES = 2;

    public Money {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("money cannot be negative: " + amount);
        }
        amount = amount.setScale(PLACES, RoundingMode.HALF_UP);
    }

    public static Money zero(CurrencyId currency) {
        return new Money(currency, BigDecimal.ZERO);
    }

    public static java.util.Optional<Money> parse(String raw, CurrencyId currency) {
        Objects.requireNonNull(raw, "raw");
        try {
            BigDecimal read = new BigDecimal(raw.trim());
            return read.signum() < 0 ? java.util.Optional.empty() : java.util.Optional.of(new Money(currency, read));
        } catch (NumberFormatException notANumber) {
            return java.util.Optional.empty();
        }
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isWhole() {
        return amount.stripTrailingZeros().scale() <= 0;
    }

    public double toDouble() {
        return amount.doubleValue();
    }

    public int toWhole() {
        return amount.setScale(0, RoundingMode.DOWN).intValueExact();
    }

    public Money plus(Money other) {
        Objects.requireNonNull(other, "other");
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException(
                    "cannot add " + other.currency + " to " + currency + ": there is no exchange rate here");
        }
        return new Money(currency, amount.add(other.amount));
    }

    @Override
    public int compareTo(Money other) {
        int byCurrency = currency.compareTo(other.currency);
        return byCurrency != 0 ? byCurrency : amount.compareTo(other.amount);
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + currency;
    }
}
