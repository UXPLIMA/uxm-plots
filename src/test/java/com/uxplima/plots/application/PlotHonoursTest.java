package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What each plot has won, walked once and then read.
 *
 * <p>The walk is the cheap half. The expensive half is the one this exists to stop: the archive is every
 * build every contest has ever kept and nothing deletes from it, so a hologram line that asked it a
 * question would walk the whole of that for every plot near every player, several times a second.
 *
 * <p>Requirement fifty eight: the result is announced, archived and worn, and the winner's plot carries
 * the honour in its info and on its hologram for ever. <b>The winner's plot stops being the winner's
 * plot.</b> The archive is keyed by plot, a plot is a square on a grid, and the next player to claim it
 * gets the same id: somebody who won a contest, gave the plot back and let a stranger claim it was
 * handing over a medal with it. The stranger's hologram said the build had won and the build was gone.
 *
 * <p>So the archive is not touched, because "for ever" is about the archive and the hall of fame still
 * lists that build under its real builders. A build is worn while one of the people who made it still
 * holds the ground, which is what "the winner's plot" says.
 */
final class PlotHonoursTest {

    private static final PlotId CATHEDRAL = PlotId.of("creative", 0, 0);

    private static final PlotId BRIDGE = PlotId.of("creative", 1, 0);

    /** Whoever holds a plot in a given case. Everything is held by its builder unless a case says not. */
    private static final Map<PlotId, UUID> HELD = new HashMap<>();

    private static PlotHonours honours(List<Integer> points, ArchivedBuild... archive) {
        PlotHonours built =
                new PlotHonours(() -> List.of(archive), () -> points, plot -> Optional.ofNullable(HELD.get(plot)));
        built.rebuild();
        return built;
    }

    @BeforeEach
    void forgetWhoHoldsWhat() {
        HELD.clear();
    }

    /** A build that won a place, still held by the person who made it. */
    private static ArchivedBuild won(PlotId plot, int place) {
        // The same person every time for one plot, because two wins on one square are two wins by the
        // builder who holds it. A case about somebody else holding it says so by name.
        UUID builder = HELD.computeIfAbsent(plot, key -> UUID.randomUUID());
        return wonBy(plot, place, builder);
    }

    /** The same, by somebody named, so a case can say who holds it afterwards. */
    private static ArchivedBuild wonBy(PlotId plot, int place, UUID builder) {
        return new ArchivedBuild(
                "autumn",
                "Autumn",
                place,
                plot,
                Set.of(builder),
                null,
                1.0d,
                Instant.EPOCH,
                "autumn-" + place + ".snapshot");
    }

    @Test
    @DisplayName("a plot that has won nothing has won nothing, and it is almost every plot")
    void nothingWonIsNothing() {
        PlotHonours honours = honours(List.of(5, 3, 2));

        assertThat(honours.of(CATHEDRAL)).isEqualTo(PlotHonours.Honour.NONE);
        assertThat(honours.of(CATHEDRAL).any()).isFalse();
        assertThat(honours.honoured()).isZero();
    }

    @Test
    @DisplayName("places are counted, the best is kept, and the points are the operator's")
    void placesAreCounted() {
        PlotHonours honours = honours(List.of(5, 3, 2), won(CATHEDRAL, 2), won(CATHEDRAL, 1), won(BRIDGE, 3));

        assertThat(honours.of(CATHEDRAL)).isEqualTo(new PlotHonours.Honour(2, 1, 8));
        assertThat(honours.of(BRIDGE)).isEqualTo(new PlotHonours.Honour(1, 3, 2));
        assertThat(honours.honoured()).isEqualTo(2);
    }

    @Test
    @DisplayName("a place the operator did not price is not an honour")
    void anunpricedPlaceIsNotAnHonour() {
        PlotHonours honours = honours(List.of(5, 3, 2), won(CATHEDRAL, 9));

        assertThat(honours.of(CATHEDRAL))
                .describedAs("entering is not an honour, and a plot that has entered forty contests and"
                        + " placed in none has won nothing")
                .isEqualTo(PlotHonours.Honour.NONE);
    }

    @Test
    @DisplayName("an operator who prices nothing has a board and a hologram line that say nothing")
    void pricingNothingHonoursNobody() {
        PlotHonours honours = honours(List.of(), won(CATHEDRAL, 1));

        assertThat(honours.of(CATHEDRAL)).isEqualTo(PlotHonours.Honour.NONE);
    }

    @Test
    @DisplayName("a plot given back and claimed by somebody else wears nothing")
    void astrangerWearsNothing() {
        UUID winner = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        ArchivedBuild build = wonBy(CATHEDRAL, 1, winner);
        HELD.put(CATHEDRAL, stranger);

        PlotHonours honours = honours(List.of(5, 3, 2), build);

        // The archive is keyed by plot and a plot is a square on a grid. Somebody who won a contest, gave
        // the plot back and let a stranger claim it was handing over a medal with it: the stranger's
        // hologram said the build had won, and the build was gone.
        assertThat(honours.of(CATHEDRAL))
                .describedAs("a medal is not part of the ground")
                .isEqualTo(PlotHonours.Honour.NONE);
        assertThat(honours.honoured()).isZero();
    }

    @Test
    @DisplayName("a plot nobody holds wears nothing either")
    void bareGroundWearsNothing() {
        ArchivedBuild build = wonBy(CATHEDRAL, 1, UUID.randomUUID());

        PlotHonours honours = honours(List.of(5, 3, 2), build);

        // A hologram over bare ground saying a contest was won there is the clearest version of this
        // being wrong, and it is what an abandoned winner's plot is until somebody claims it.
        assertThat(honours.of(CATHEDRAL)).isEqualTo(PlotHonours.Honour.NONE);
    }

    @Test
    @DisplayName("a team's plot wears it while any of them still holds it")
    void ateamsPlotKeepsIt() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        ArchivedBuild build = new ArchivedBuild(
                "autumn",
                "Autumn",
                1,
                CATHEDRAL,
                Set.of(first, second),
                "The Bricklayers",
                1.0d,
                Instant.EPOCH,
                "autumn-1.snapshot");
        HELD.put(CATHEDRAL, second);

        // One of them keeps the plot at the end of a contest that handed its ground out, and the other
        // three are written on as people who may build there. The build is still theirs.
        assertThat(honours(List.of(5, 3, 2), build).of(CATHEDRAL).any()).isTrue();
    }

    @Test
    @DisplayName("a rebuild replaces the whole answer rather than adding to it")
    void arebuildReplaces() {
        ArchivedBuild build = won(CATHEDRAL, 1);
        PlotHonours honours = new PlotHonours(
                () -> List.of(build), () -> List.of(5, 3, 2), plot -> Optional.ofNullable(HELD.get(plot)));
        honours.rebuild();
        honours.rebuild();

        assertThat(honours.of(CATHEDRAL))
                .describedAs("a walk that added to the last one would double every plot's honours every"
                        + " time the timer fired")
                .isEqualTo(new PlotHonours.Honour(1, 1, 5));
    }
}
