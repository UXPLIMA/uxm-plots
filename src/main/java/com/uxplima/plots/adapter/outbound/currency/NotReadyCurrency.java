package com.uxplima.plots.adapter.outbound.currency;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;

public final class NotReadyCurrency implements Currency {

    private final CurrencyId id;
    private final String why;

    public NotReadyCurrency(CurrencyId id, String why) {
        this.id = Objects.requireNonNull(id, "id");
        this.why = Objects.requireNonNull(why, "why");
    }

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
