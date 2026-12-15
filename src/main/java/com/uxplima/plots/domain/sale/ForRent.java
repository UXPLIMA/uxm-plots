package com.uxplima.plots.domain.sale;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;

public record ForRent(PlotId plot, UUID owner, Money price, Duration period, Instant listedAt) {

    public ForRent {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(price, "price");
        Objects.requireNonNull(period, "period");
        Objects.requireNonNull(listedAt, "listedAt");
        if (price.isZero()) {
            throw new IllegalArgumentException("a plot lent for nothing is a trust grant rather than a rent");
        }
        if (period.isZero() || period.isNegative()) {
            throw new IllegalArgumentException("a rent has to run for a length of time");
        }
    }

    public boolean stillLetBy(UUID holder) {
        Objects.requireNonNull(holder, "holder");
        return owner.equals(holder);
    }
}
