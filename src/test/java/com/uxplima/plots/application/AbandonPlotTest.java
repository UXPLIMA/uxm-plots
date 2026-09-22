package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.report.Report;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Giving a plot back, and the two people who may not. */
final class AbandonPlotTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID member = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 4, 4);
    private final FakePlotRepository plots = new FakePlotRepository();
    private final FakeForgetting told = new FakeForgetting();
    private final FakeGuestbookRepository notes = new FakeGuestbookRepository();
    private final FakeTipRepository tipped = new FakeTipRepository();
    private final FakeReportRepository filed = new FakeReportRepository();
    private final AbandonPlot abandon = new AbandonPlot(plots, told, told, notes, tipped, filed);

    @Test
    @DisplayName("the owner gives it back, and the row goes")
    void theOwnerGivesItBack() {
        Plot plot = Plot.claimedBy(id, owner, NOW);
        plots.given(plot);

        assertThat(abandon.run(owner, id)).isEqualTo(new AbandonPlot.Outcome.Abandoned(plot));
        assertThat(plots.find(id)).isEmpty();
    }

    @Test
    @DisplayName("everything said about the plot goes with it, or the next owner inherits it")
    void everythingSaidAboutItGoesWithIt() {
        // A plot is a square on a grid and the next player to claim it gets the same id. A rating left
        // behind is somebody inheriting four and a half stars for a build they never saw.
        plots.given(Plot.claimedBy(id, owner, NOW));
        filed.save(Report.filed(id, member, NoteText.of("griefed", 120, java.util.List.of()), NOW));

        abandon.run(owner, id);

        assertThat(told.forgotten).containsExactly(id, id);
        assertThat(notes.forgotten).containsExactly(id);
        assertThat(tipped.forgotten).containsExactly(id);
        // The one that was missing. A report left behind is a complaint in the queue about a build nobody
        // can see, and the member of staff who works through it teleports to the next owner's plot and
        // decides on it.
        assertThat(filed.size()).isZero();
    }

    @Test
    @DisplayName("a refused abandon leaves every store alone")
    void arefusalForgetsNothing() {
        plots.given(Plot.claimedBy(id, owner, NOW).withMember(member, TrustGrade.ALL));

        abandon.run(member, id);

        assertThat(told.forgotten).isEmpty();
        assertThat(notes.forgotten).isEmpty();
        assertThat(tipped.forgotten).isEmpty();
        assertThat(filed.size()).isZero();
    }

    @Test
    @DisplayName("a member holding every grade still may not, because it is not theirs to destroy")
    void amemberMayNot() {
        Plot plot = Plot.claimedBy(id, owner, NOW).withMember(member, TrustGrade.ALL);
        plots.given(plot);

        assertThat(abandon.run(member, id)).isEqualTo(new AbandonPlot.Outcome.NotTheOwner(plot));
        assertThat(plots.deletes).isZero();
        assertThat(plots.find(id)).isPresent();
    }

    @Test
    @DisplayName("a plot nobody owns says so rather than pretending it worked")
    void anUnclaimedPlotSaysSo() {
        assertThat(abandon.run(owner, id)).isEqualTo(new AbandonPlot.Outcome.NotClaimed(id));
        assertThat(plots.deletes).isZero();
    }

    @Test
    @DisplayName("the answer carries the plot, so the caller can deal with the blocks")
    void theAnswerCarriesThePlot() {
        Plot plot = Plot.claimedBy(id, owner, NOW);
        plots.given(plot);

        AbandonPlot.Outcome outcome = abandon.run(owner, id);

        assertThat(((AbandonPlot.Outcome.Abandoned) outcome).plot().id()).isEqualTo(id);
    }
}
