package com.uxplima.plots.application.port;

import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Currency {

    CurrencyId id();

    boolean isReady();

    boolean paysOffline();

    default boolean livesInThePlayer() {
        return !paysOffline();
    }

    boolean isWhole();

    Money balanceOf(UUID player);

    boolean take(UUID player, Money amount);

    boolean give(UUID player, Money amount);
}
