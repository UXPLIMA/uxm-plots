package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;
import java.util.function.BiConsumer;

import com.uxplima.plots.application.port.GuestbookRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.RatingRepository;
import com.uxplima.plots.application.port.RentRepository;
import com.uxplima.plots.application.port.ReportRepository;
import com.uxplima.plots.application.port.SaleRepository;
import com.uxplima.plots.application.port.TipRepository;
import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class AbandonPlot {

    private final PlotRepository plots;
    private final RatingRepository ratings;
    private final VisitRepository visits;
    private final GuestbookRepository notes;
    private final TipRepository tips;

    private final ReportRepository reports;

    private final SaleRepository sales;

    private final RentRepository rents;

    private final BiConsumer<UUID, PlotId> unmerge;

    public AbandonPlot(
            PlotRepository plots,
            RatingRepository ratings,
            VisitRepository visits,
            GuestbookRepository notes,
            TipRepository tips,
            ReportRepository reports,
            SaleRepository sales,
            RentRepository rents,
            BiConsumer<UUID, PlotId> unmerge) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.visits = Objects.requireNonNull(visits, "visits");
        this.notes = Objects.requireNonNull(notes, "notes");
        this.tips = Objects.requireNonNull(tips, "tips");
        this.reports = Objects.requireNonNull(reports, "reports");
        this.sales = Objects.requireNonNull(sales, "sales");
        this.rents = Objects.requireNonNull(rents, "rents");
        this.unmerge = Objects.requireNonNull(unmerge, "unmerge");
    }

    @NullMarked
    public sealed interface Outcome {

        record Abandoned(Plot plot) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotTheOwner(Plot plot) implements Outcome {}
    }

    public java.util.Optional<Outcome> refusal(UUID player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");
        var held = plots.find(id);
        if (held.isEmpty()) {
            return java.util.Optional.of(new Outcome.NotClaimed(id));
        }
        if (!held.get().isOwner(player)) {
            return java.util.Optional.of(new Outcome.NotTheOwner(held.get()));
        }
        return java.util.Optional.empty();
    }

    public Outcome run(UUID player, PlotId id) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(id, "id");

        var held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        if (!plot.isOwner(player)) {
            return new Outcome.NotTheOwner(plot);
        }
        unmerge.accept(player, id);
        plots.delete(id);
        ratings.forget(id);
        visits.forget(id);
        notes.forget(id);
        tips.forget(id);
        reports.forget(id);
        sales.remove(id);
        rents.removeOffer(id);
        return new Outcome.Abandoned(plot);
    }
}
