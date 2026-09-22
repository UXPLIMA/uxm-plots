package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.application.port.GuestbookRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.RatingRepository;
import com.uxplima.plots.application.port.ReportRepository;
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

    public AbandonPlot(
            PlotRepository plots,
            RatingRepository ratings,
            VisitRepository visits,
            GuestbookRepository notes,
            TipRepository tips,
            ReportRepository reports) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.visits = Objects.requireNonNull(visits, "visits");
        this.notes = Objects.requireNonNull(notes, "notes");
        this.tips = Objects.requireNonNull(tips, "tips");
        this.reports = Objects.requireNonNull(reports, "reports");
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
        plots.delete(id);
        ratings.forget(id);
        visits.forget(id);
        notes.forget(id);
        tips.forget(id);
        reports.forget(id);
        return new Outcome.Abandoned(plot);
    }
}
