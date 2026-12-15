package com.uxplima.plots.domain.across;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;

public record Handoff(UUID player, PlotId plot, Instant madeAt) {

    public Handoff {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(madeAt, "madeAt");
    }

    public boolean stillMeantAt(Instant now, Duration within) {
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(within, "within");
        return !now.isAfter(madeAt.plus(within));
    }
}
