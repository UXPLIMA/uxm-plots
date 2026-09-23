package com.uxplima.plots.adapter.outbound.currency;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;

/**
 * What an economy's answer leaves a player to spend.
 *
 * <p>Vault and Treasury answer a balance as a double, and a double can be a debt or not a number at all. Both
 * went straight into a money, which cannot be negative, so a player an economy let into debt made the balance
 * read throw: out of a payment on the async lane, and out of a window whose button asked whether they could
 * afford it. A debt holds nothing to spend and is read as nothing.
 *
 * <p>Cut down to the cent rather than rounded. A money keeps two places and rounds half up, so a balance of
 * 12.345 read as 12.35: half a cent more than the player holds, which is the one direction a balance must never
 * be wrong in.
 */
final class Balances {

    private Balances() {}

    /** A balance an economy answered, as money that can be spent. */
    static Money spendable(CurrencyId id, double answered) {
        if (!Double.isFinite(answered) || answered <= 0.0d) {
            return Money.zero(id);
        }
        return new Money(id, BigDecimal.valueOf(answered).setScale(Money.PLACES, RoundingMode.DOWN));
    }
}
