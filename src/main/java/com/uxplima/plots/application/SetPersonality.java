package com.uxplima.plots.application;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.plots.domain.personality.Personality;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class SetPersonality {

    @FunctionalInterface
    public interface OnOffer {
        boolean to(UUID player, Kind kind, String id);
    }

    @NullMarked
    public sealed interface Outcome {

        record Changed(Plot plot, Kind kind) implements Outcome {}

        record Unchanged(Plot plot, Kind kind) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotAllowed(Plot plot) implements Outcome {}

        record NotOnOffer(Kind kind, String named) implements Outcome {}
    }

    private final PlotRepository plots;
    private final OnOffer offered;

    public SetPersonality(PlotRepository plots, OnOffer offered) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.offered = Objects.requireNonNull(offered, "offered");
    }

    public Outcome set(UUID actor, PlotId id, Kind kind, @Nullable String chosen) {
        return plots.locked(Objects.requireNonNull(id, "id"), () -> setHeld(actor, id, kind, chosen));
    }

    private Outcome setHeld(UUID actor, PlotId id, Kind kind, @Nullable String chosen) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (!plot.may(actor, TrustGrade.SETTINGS)) {
            return new Outcome.NotAllowed(plot);
        }
        if (chosen != null && !offered.to(actor, kind, chosen)) {
            return new Outcome.NotOnOffer(kind, chosen);
        }
        Personality changed = plot.personality().with(kind, chosen);
        if (changed.equals(plot.personality())) {
            return new Outcome.Unchanged(plot, kind);
        }
        Plot saved = plot.withPersonality(changed);
        plots.save(saved);
        return new Outcome.Changed(saved, kind);
    }

    public static OnOffer offeredWhen(
            BiPredicate<UUID, String> mayUse, java.util.function.BiPredicate<Kind, String> exists) {
        Objects.requireNonNull(mayUse, "mayUse");
        Objects.requireNonNull(exists, "exists");
        return (player, kind, id) -> exists.test(kind, id) && mayUse.test(player, id);
    }
}
