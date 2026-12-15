package com.uxplima.plots.domain.sale;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;

public record ForSale(PlotId plot, UUID seller, Money price, Instant listedAt) {

    public ForSale {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(seller, "seller");
        Objects.requireNonNull(price, "price");
        Objects.requireNonNull(listedAt, "listedAt");
        if (price.isZero()) {
            throw new IllegalArgumentException("a plot given away for nothing is a transfer rather than a sale");
        }
    }

    public boolean stillSoldBy(UUID owner) {
        Objects.requireNonNull(owner, "owner");
        return seller.equals(owner);
    }
}
