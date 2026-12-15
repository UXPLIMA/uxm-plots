package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class BanFromPlot {

    private final PlotRepository plots;

    private final Predicate<UUID> cannotBeShutOut;

    private final java.util.function.BiConsumer<UUID, PlotId> putOut;

    public BanFromPlot(
            PlotRepository plots, Predicate<UUID> cannotBeShutOut, java.util.function.BiConsumer<UUID, PlotId> putOut) {
        this.putOut = Objects.requireNonNull(putOut, "putOut");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.cannotBeShutOut = Objects.requireNonNull(cannotBeShutOut, "cannotBeShutOut");
    }

    @NullMarked
    public sealed interface Outcome {

        record Banned(Plot plot, UUID player) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotTheOwner(Plot plot) implements Outcome {}

        record TheOwner(Plot plot) implements Outcome {}

        record AlreadyBanned(Plot plot, UUID player) implements Outcome {}

        record TheyAreStaff(Plot plot, UUID player) implements Outcome {}
    }

    public Outcome run(UUID actor, PlotId id, UUID player) {
        return plots.locked(Objects.requireNonNull(id, "id"), () -> runHeld(actor, id, player));
    }

    private Outcome runHeld(UUID actor, PlotId id, UUID player) {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(player, "player");

        var held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (!plot.isOwner(actor)) {
            return new Outcome.NotTheOwner(plot);
        }
        if (plot.isOwner(player)) {
            return new Outcome.TheOwner(plot);
        }
        if (cannotBeShutOut.test(player)) {
            return new Outcome.TheyAreStaff(plot, player);
        }
        if (plot.isBanned(player)) {
            return new Outcome.AlreadyBanned(plot, player);
        }
        Plot changed = plot.withBan(player);
        plots.save(changed);
        putOut.accept(player, changed.id());
        return new Outcome.Banned(changed, player);
    }
}
