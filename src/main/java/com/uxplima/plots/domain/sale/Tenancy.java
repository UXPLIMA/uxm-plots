package com.uxplima.plots.domain.sale;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;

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

    public static Tenancy starting(PlotId plot, UUID tenant, UUID owner, Instant now, Duration period) {
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(period, "period");
        return new Tenancy(plot, tenant, owner, now, now.plus(period));
    }

    public boolean runsAt(Instant now) {
        Objects.requireNonNull(now, "now");
        return now.isBefore(until);
    }

    public Duration leftAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Duration left = Duration.between(now, until);
        return left.isNegative() ? Duration.ZERO : left;
    }

    public Tenancy extendedBy(Duration period, Instant now) {
        Objects.requireNonNull(period, "period");
        Objects.requireNonNull(now, "now");
        Instant from = until.isAfter(now) ? until : now;
        return new Tenancy(plot, tenant, owner, this.from, from.plus(period));
    }
}
