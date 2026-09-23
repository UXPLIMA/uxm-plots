package com.uxplima.plots.adapter.inbound.command;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.world.PlotWorldSpec;

/**
 * Which plot world an auto claim takes a plot in.
 *
 * <p>The world the player stands in when it is a plot world. Otherwise the one the operator named, and the first
 * plot world when they named none or named one that is not a plot world. It used to be only the first answer,
 * so a player who had just joined a server with a lobby typed the one command meant for them and was told there
 * are no plots in this world.
 */
final class AutoWorld {

    private AutoWorld() {}

    static Optional<PlotWorldSpec> choose(Optional<PlotWorldSpec> standingIn, List<PlotWorldSpec> all, String named) {
        Objects.requireNonNull(standingIn, "standingIn");
        Objects.requireNonNull(all, "all");
        Objects.requireNonNull(named, "named");
        if (standingIn.isPresent()) {
            return standingIn;
        }
        Optional<PlotWorldSpec> chosen =
                all.stream().filter(spec -> spec.world().equals(named)).findFirst();
        return chosen.isPresent() ? chosen : all.stream().findFirst();
    }
}
