package com.uxplima.plots.adapter.outbound.currency;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;

/**
 * A currency the operator declared and whose backing is not here.
 *
 * <p>Vault is not installed; a placeholder names an expansion nobody has; the file asked for a type this
 * release does not know. All three are the same thing to everybody above: a currency that exists, is
 * listed, and cannot be used yet.
 *
 * <p>It is a value rather than an absence for a reason. Dropping it from the list would make every id
 * already in the database mean nothing, a price naming it would read as a typo, and installing the plugin
 * tomorrow would not bring any of it back. This way the server starts, the reason reaches the console once,
 * whatever wanted to pay says so out loud, and the day the plugin arrives nothing has to change.
 *
 * <p>It never moves money. Not "returns false after trying": it does not try. A currency that is not ready
 * is one this plugin has no way to ask.
 */
public final class NotReadyCurrency implements Currency {

    private final CurrencyId id;
    private final String why;

    public NotReadyCurrency(CurrencyId id, String why) {
        this.id = Objects.requireNonNull(id, "id");
        this.why = Objects.requireNonNull(why, "why");
    }

    /** What an operator has to read in the console to fix it. */
    public String why() {
        return why;
    }

    @Override
    public CurrencyId id() {
        return id;
    }

    @Override
    public boolean isReady() {
        return false;
    }

    @Override
    public boolean paysOffline() {
        return false;
    }

    @Override
    public boolean isWhole() {
        return true;
    }

    @Override
    public Money balanceOf(UUID player) {
        Objects.requireNonNull(player, "player");
        return Money.zero(id);
    }

    @Override
    public boolean take(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        return false;
    }

    @Override
    public boolean give(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        return false;
    }
}
