package com.uxplima.plots.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * An amount, and what it is an amount of.
 *
 * <p>The currency travels with the number and is never dropped. Nothing here converts: this plugin has no
 * exchange rate and it must never invent one, so a tip in one currency and a claim price in another are two
 * unrelated numbers that happen to be written the same way.
 *
 * <p>{@link BigDecimal} rather than a double. A double cannot hold 0.1, and a server whose economy is in
 * whole coins does not care while a server whose economy is in fractions ends up a penny short once a
 * thousand transactions. Money is the one place where the cheap type is the wrong one.
 *
 * @param currency which way of paying
 * @param amount how much, never negative
 */
@NullMarked
public record Money(CurrencyId currency, BigDecimal amount) implements Comparable<Money> {

    /** How many places an amount is kept to. Two, which is what every currency this plugin meets uses. */
    public static final int PLACES = 2;

    public Money {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("money cannot be negative: " + amount);
        }
        amount = amount.setScale(PLACES, RoundingMode.HALF_UP);
    }

    /** Nothing, in this currency, which is what a plot nobody has tipped holds. */
    public static Money zero(CurrencyId currency) {
        return new Money(currency, BigDecimal.ZERO);
    }

    /** Read a number somebody typed or a file wrote, or nothing when it is not one. */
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

    /** Whether this is a whole number, which is what a currency counted in items or levels needs. */
    public boolean isWhole() {
        return amount.stripTrailingZeros().scale() <= 0;
    }

    /** The same amount as a plain number, for a currency whose plugin speaks in doubles. */
    public double toDouble() {
        return amount.doubleValue();
    }

    /** The same amount rounded down to a whole number, for a currency counted in items or levels. */
    public int toWhole() {
        return amount.setScale(0, RoundingMode.DOWN).intValueExact();
    }

    /** Two amounts added, which the two have to be of the same thing. */
    public Money plus(Money other) {
        Objects.requireNonNull(other, "other");
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException(
                    "cannot add " + other.currency + " to " + currency + ": there is no exchange rate here");
        }
        return new Money(currency, amount.add(other.amount));
    }

    /**
     * Compares two amounts of the same currency.
     *
     * <p>Two amounts of different currencies are ordered by the currency first, so a sorted list of mixed
     * money is grouped rather than interleaved. It is never a claim that one is worth more than the other.
     */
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
