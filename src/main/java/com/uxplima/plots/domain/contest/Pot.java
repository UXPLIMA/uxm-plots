package com.uxplima.plots.domain.contest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;

/**
 * What a contest has to pay out, built from the entry fees and whatever the operator put in.
 *
 * <p>Per currency and never added together, for the reason nothing in this plugin converts: a contest that
 * took an entry fee in diamonds and had a hundred coins added to it has two pots, and the ladder shares
 * each of them out separately.
 *
 * <p>A share is worked out from the whole pot every time rather than by taking money out as it goes, so the
 * places do not depend on the order they are paid in. Rounding is down, and what is left over stays
 * unpaid: a pot that rounded up would pay out more than it holds, and a server that ran that contest fifty
 * times would notice.
 */
public record Pot(Map<CurrencyId, Money> byCurrency) {

    /** A contest that nobody has paid into. */
    public static final Pot EMPTY = new Pot(Map.of());

    public Pot {
        Objects.requireNonNull(byCurrency, "byCurrency");
        byCurrency = Map.copyOf(byCurrency);
    }

    /** The pot of one currency, which is nothing when nobody paid in it. */
    public Money of(CurrencyId currency) {
        Objects.requireNonNull(currency, "currency");
        return byCurrency.getOrDefault(currency, Money.zero(currency));
    }

    /** Every currency this pot holds, so a caller can share out each of them. */
    public List<Money> all() {
        return List.copyOf(byCurrency.values());
    }

    public boolean isEmpty() {
        return byCurrency.values().stream().allMatch(Money::isZero);
    }

    /** The same pot with one more payment in it. */
    public Pot plus(Money amount) {
        Objects.requireNonNull(amount, "amount");
        Map<CurrencyId, Money> added = new LinkedHashMap<>(byCurrency);
        added.merge(amount.currency(), amount, Money::plus);
        return new Pot(added);
    }

    /**
     * What one of {@code among} people behind a place takes of that place's share, rounded down.
     *
     * <p>Down, always, so the fractions of a unit stay unpaid rather than being paid twice. Rounding is not
     * what keeps a ladder inside the pot: shares that add up past one would still pay out past it, and the
     * ladder scales those down when it is read.
     *
     * <p>A team is paid a share once, divided between its members. Handed to each of them whole, a team of
     * four on half the pot takes twice the pot, and the pot pays out what nobody paid into it.
     */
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
