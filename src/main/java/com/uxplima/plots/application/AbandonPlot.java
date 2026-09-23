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

/**
 * Giving a plot back.
 *
 * <p>This use case only takes the row away. What happens to the blocks is a separate decision and a
 * separate piece of work: it runs in batches, it can take a while on a large plot, and a player whose
 * command returned before it finished should still see it happen. Keeping the two apart is also what lets
 * a server turn the wipe off and hand the build over as it stands.
 *
 * <p>Only the owner may do it. A member with every grade still may not, because abandoning destroys what
 * everybody else built and that is the owner's to decide.
 *
 * <p>Everything said about the plot goes with it: the ratings, the visits, the guestbook and the tips. This is not
 * tidiness. A plot is a square on a grid and the next player to claim it gets the same id, so a rating left
 * behind is somebody inheriting four and a half stars for a build they never saw, and a visit count left
 * behind is a gallery ranking an empty square. The stores all offered a way to forget and nothing called
 * one of them until this was noticed.
 */
@NullMarked
public final class AbandonPlot {

    private final PlotRepository plots;
    private final RatingRepository ratings;
    private final VisitRepository visits;
    private final GuestbookRepository notes;
    private final TipRepository tips;

    /**
     * What somebody said was wrong with the build, which goes with the build.
     *
     * <p>Last onto this list and the one that was missing. A report outlives the plot only if nobody
     * forgets it: a build handed back with an open report keeps the report, a new owner claims the same
     * ground, and the queue still holds a complaint about a build nobody can see. The member of staff who
     * works through it teleports to somebody else's plot and decides on it.
     */
    private final ReportRepository reports;

    /**
     * The sign, if one is up.
     *
     * <p>Both readers already refuse a sign whose seller is no longer the owner, so this is not what stops
     * a stranger buying a plot out from under its new owner. It is that a row keyed to a plot that does not
     * exist has no reason to be in the database, and the next thing to read it will be written by somebody
     * who does not know about the filter.
     */
    private final SaleRepository sales;

    /** The letting sign, for the same reason. */
    private final RentRepository rents;

    /**
     * Told to break up whatever group holds this plot, before anything else is written about it.
     *
     * <p>A seam rather than the merge store, and that is not a style choice: exactly three classes in this
     * plugin may know merges exist, because the one place that forgets is a visitor breaking blocks in one
     * half of a plot. {@code OneAnswerForAMergedPlotTest} fails the build over a fourth.
     *
     * <p>Why it has to happen at all: a merge answers every question about a member with the root's plot,
     * and asks nobody who owns either. <b>A group that outlives one of its members hands the next player to
     * claim that square somebody else's build.</b> They stand on their own ground and the plugin tells them
     * it belongs to the person who abandoned it, with their flags and their trust list, and no command
     * about the square reaches the square.
     */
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

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** It is free again, and these are the blocks to deal with. */
        record Abandoned(Plot plot) implements Outcome {}

        /** Nobody owns it, so there is nothing to give back. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** They are not the owner. */
        record NotTheOwner(Plot plot) implements Outcome {}
    }

    /**
     * Why this player may not give this plot up, asked without changing anything.
     *
     * <p>Asked before a picture is taken, because a picture is not free: a forced one pushes the oldest forced
     * one out, and a stranger who could make one by typing abandon on somebody else's plot could push out the
     * only good picture its owner had.
     */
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
        // The group first. Everything below reads the plot by its id, and a merged view answers a member
        // with its root, so the group has to stop holding this square before anything is written about it.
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
