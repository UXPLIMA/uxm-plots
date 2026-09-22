package com.uxplima.plots.domain.sale;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;

/**
 * A plot its owner has put up to rent.
 *
 * <p>A sign, like a sale's, and the plot stays theirs throughout. What it says is what somebody else would
 * pay to build here for a while, and the owner takes it down whenever they like.
 *
 * <p>The period is a length rather than an end date, because a sign is an offer and not a booking. Two
 * people renting the same plot a month apart each get their own period from the day they paid.
 *
 * @param price what one period costs
 * @param period how long one period is
 */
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

    /** Whether the person who put the sign up still owns the plot. */
    public boolean stillLetBy(UUID holder) {
        Objects.requireNonNull(holder, "holder");
        return owner.equals(holder);
    }
}
