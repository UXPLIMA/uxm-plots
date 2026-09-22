package com.uxplima.plots.application;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;

/**
 * A currency in a map, with every one of its four awkward answers under a test's control.
 *
 * <p>Whether it is ready, whether it reaches an absent player, whether it counts in whole numbers, and
 * whether a give fails after a take worked. That last one is the case nobody writes a test for and the one
 * that costs a player their money, so it is a switch here rather than something to mock.
 */
final class FakeCurrency implements Currency {

    private final CurrencyId id;
    private final Map<UUID, BigDecimal> balances = new HashMap<>();

    boolean ready = true;
    boolean paysOffline = true;
    boolean whole;

    /**
     * Whoever cannot be given anything, or nobody.
     *
     * <p>One player rather than a switch over the whole currency, and the difference is what makes the
     * put back visible. A give that failed for everybody failed for the refund too, so the case named
     * after putting the money back could only ever check the answer and never the money: deleting the
     * refund line left it green. A real economy refuses one account, not all of them.
     */
    @org.jspecify.annotations.Nullable UUID cannotBePaid;

    /** A second account refused, for the case where the refund fails as well as the payment. */
    @org.jspecify.annotations.Nullable UUID cannotBePaidEither;

    FakeCurrency(String id) {
        this.id = new CurrencyId(id);
    }

    void given(UUID player, String amount) {
        balances.put(player, new BigDecimal(amount));
    }

    /**
     * What a player holds, as a plain number.
     *
     * <p>Stripped of trailing zeros, because {@link Money} keeps two places and a test that compared the
     * text would be a test about the scale rather than about the amount.
     */
    String balanceText(UUID player) {
        return balances.getOrDefault(player, BigDecimal.ZERO)
                .stripTrailingZeros()
                .toPlainString();
    }

    @Override
    public CurrencyId id() {
        return id;
    }

    @Override
    public boolean isReady() {
        return ready;
    }

    @Override
    public boolean paysOffline() {
        return paysOffline;
    }

    @Override
    public boolean isWhole() {
        return whole;
    }

    @Override
    public Money balanceOf(UUID player) {
        return new Money(id, balances.getOrDefault(player, BigDecimal.ZERO));
    }

    @Override
    public boolean take(UUID player, Money amount) {
        Objects.requireNonNull(amount, "amount");
        BigDecimal held = balances.getOrDefault(player, BigDecimal.ZERO);
        if (held.compareTo(amount.amount()) < 0) {
            return false;
        }
        balances.put(player, held.subtract(amount.amount()));
        return true;
    }

    @Override
    public boolean give(UUID player, Money amount) {
        if (player.equals(cannotBePaid) || player.equals(cannotBePaidEither)) {
            return false;
        }
        balances.merge(player, amount.amount(), BigDecimal::add);
        return true;
    }
}
