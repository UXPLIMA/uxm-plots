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
     * What a share of this pot comes to, rounded down.
     *
     * <p>Down, always. A ladder whose shares add up to a little over one, which is what happens when an
     * operator writes 0.5, 0.3 and 0.25, would otherwise pay out more than the pot holds. Rounding down
     * means the last few units stay unpaid, which is the only end of the mistake nobody loses money on.
     */
    public Money shareOf(CurrencyId currency, double share) {
        Objects.requireNonNull(currency, "currency");
        if (share <= 0.0d) {
            return Money.zero(currency);
        }
        BigDecimal whole = of(currency).amount();
        return new Money(currency, whole.multiply(BigDecimal.valueOf(share)).setScale(Money.PLACES, RoundingMode.DOWN));
    }
}
