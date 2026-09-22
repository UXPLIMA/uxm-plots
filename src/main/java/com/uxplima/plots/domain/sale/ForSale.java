package com.uxplima.plots.domain.sale;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;

/**
 * A plot its owner has put up for sale.
 *
 * <p>A sign rather than an escrow. The plot is still theirs, they still build on it, they still hold the
 * keys; what this says is what somebody else would have to pay to take it over. An owner who changed their
 * mind takes the sign down and nothing has moved.
 *
 * <p>The seller is written down beside the plot, and that is not redundant. A plot that changed hands while
 * a sign was up would otherwise pay the money to whoever owns it now, which is the buyer: the sign has to
 * remember who put it there, and a sign whose seller no longer owns the plot is a sign that has expired.
 *
 * @param price what somebody else pays to take it over
 * @param listedAt when the sign went up, which is what an operator reads when somebody asks
 */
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

    /** Whether the person who put the sign up still owns the plot. */
    public boolean stillSoldBy(UUID owner) {
        Objects.requireNonNull(owner, "owner");
        return seller.equals(owner);
    }
}
