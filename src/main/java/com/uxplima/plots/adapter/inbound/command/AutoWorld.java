package com.uxplima.plots.adapter.inbound.command;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.world.PlotWorldSpec;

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
