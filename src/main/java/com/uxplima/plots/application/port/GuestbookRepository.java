package com.uxplima.plots.application.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.GuestbookNote;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * The notes visitors have left.
 *
 * <p>Off a region thread, like every other port here.
 */
@NullMarked
public interface GuestbookRepository {

    /** Every note on one plot, the pinned one first and then the newest. */
    List<GuestbookNote> of(PlotId plot);

    /** When this player last wrote on this plot, which the cooldown is measured from. */
    Optional<Instant> lastWrote(PlotId plot, UUID author);

    /** Write a note. */
    void save(GuestbookNote note);

    /** Take one note away, named by who wrote it and when. */
    void remove(PlotId plot, UUID author, Instant when);

    /** Take every note on a plot away, which abandoning one does. */
    void forget(PlotId plot);
}
