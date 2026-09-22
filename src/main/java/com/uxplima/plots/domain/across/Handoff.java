package com.uxplima.plots.domain.across;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;

/**
 * Somebody on their way to a plot on another server.
 *
 * <p>Written before the transfer and read by whoever they land on. It is the only thing that crosses,
 * because everything else about the plot is in the database both servers already share.
 *
 * <p><b>It goes stale.</b> A transfer that fails, a proxy that refuses, a player who closes the game on
 * the way: each of those leaves a row, and a row with no age would put somebody on a plot next week when
 * they happened to log in, with no idea why. Whoever reads it deletes it either way.
 *
 * @param madeAt when the sending server wrote it, which is what decides whether it is still meant
 */
public record Handoff(UUID player, PlotId plot, Instant madeAt) {

    public Handoff {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(madeAt, "madeAt");
    }

    /**
     * Whether this is still somebody arriving rather than something left behind.
     *
     * <p>Measured from when it was written rather than from when they arrive, because the one thing that
     * is certainly true is when the button was pressed.
     */
    public boolean stillMeantAt(Instant now, Duration within) {
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(within, "within");
        return !now.isAfter(madeAt.plus(within));
    }
}
