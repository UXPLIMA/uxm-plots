package com.uxplima.plots.domain.sale;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;

/**
 * Somebody renting a plot for a while.
 *
 * <p><b>Ownership does not move.</b> The plot is the owner's throughout, and what the tenant has is the
 * right to build on it until a moment. That is the whole of the arrangement, and it is why a rent that runs
 * out cannot destroy anything: there is nothing to undo, because nothing was moved.
 *
 * <p><b>Whether it has run out is worked out from the clock.</b> Not a flag, not a sweep, not a state
 * anybody writes. A stored "lapsed" is wrong every time the server is down over the moment it should have
 * changed, and a sweep that set it is a sweep somebody eventually asks to also tidy the plot up.
 *
 * @param until the moment the right to build ends, which is the only thing that ends
 */
public record Tenancy(PlotId plot, UUID tenant, UUID owner, Instant from, Instant until) {

    public Tenancy {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(tenant, "tenant");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(until, "until");
        if (!until.isAfter(from)) {
            throw new IllegalArgumentException("a tenancy that ends before it starts is not a tenancy");
        }
        if (tenant.equals(owner)) {
            throw new IllegalArgumentException("nobody rents their own plot: they already build on it");
        }
    }

    /** One starting now and running for a period. */
    public static Tenancy starting(PlotId plot, UUID tenant, UUID owner, Instant now, Duration period) {
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(period, "period");
        return new Tenancy(plot, tenant, owner, now, now.plus(period));
    }

    /** Whether the tenant may still build, which is the only question anybody asks of this. */
    public boolean runsAt(Instant now) {
        Objects.requireNonNull(now, "now");
        return now.isBefore(until);
    }

    /** How much longer it runs, which is never negative. */
    public Duration leftAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Duration left = Duration.between(now, until);
        return left.isNegative() ? Duration.ZERO : left;
    }

    /**
     * The same tenancy, running one more period.
     *
     * <p>Added to whichever is later, the end or now. A tenant who renews early keeps what they paid for;
     * one who renews a week after it lapsed gets a period from today rather than a period that started
     * last week and is already half gone.
     */
    public Tenancy extendedBy(Duration period, Instant now) {
        Objects.requireNonNull(period, "period");
        Objects.requireNonNull(now, "now");
        Instant from = until.isAfter(now) ? until : now;
        return new Tenancy(plot, tenant, owner, this.from, from.plus(period));
    }
}
