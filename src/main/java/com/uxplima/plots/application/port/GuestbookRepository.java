package com.uxplima.plots.application.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.GuestbookNote;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface GuestbookRepository {

    List<GuestbookNote> of(PlotId plot);

    Optional<Instant> lastWrote(PlotId plot, UUID author);

    void save(GuestbookNote note);

    void remove(PlotId plot, UUID author, Instant when);

    void forget(PlotId plot);
}
