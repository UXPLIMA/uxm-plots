package com.uxplima.plots.application.port;

import java.util.UUID;
import java.util.function.Consumer;

import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Wallets {

    void take(UUID who, Currency currency, Money amount, Consumer<Boolean> then);

    void give(UUID who, Currency currency, Money amount, Consumer<Boolean> then);

    void balance(UUID who, Currency currency, Consumer<Money> then);
}
