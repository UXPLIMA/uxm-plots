package com.uxplima.plots.application.port;

import java.util.Optional;

import com.uxplima.plots.domain.CurrencyId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Currencies {

    Optional<Currency> find(CurrencyId id);

    Optional<Currency> preferred();
}
