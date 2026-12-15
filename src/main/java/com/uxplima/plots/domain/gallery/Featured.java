package com.uxplima.plots.domain.gallery;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record Featured(PlotId plot, Showcase row, UUID by, Instant from, Instant until) {

    public static final Instant FOREVER = Instant.parse("9999-12-31T23:59:59Z");

    public Featured {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(row, "row");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(until, "until");
        if (until.isBefore(from)) {
            throw new IllegalArgumentException("a row that ends before it starts shows nothing");
        }
    }

    public boolean showingAt(Instant now) {
        Objects.requireNonNull(now, "now");
        return !now.isBefore(from) && now.isBefore(until);
    }
}
