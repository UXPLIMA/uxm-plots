package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.contest.Afterwards;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.FreshPlots;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.helpers.NOPLogger;

/**
 * The ground a contest handed out goes where its file says, and nobody else's ground goes anywhere.
 *
 * <p>Requirement sixty five gives two answers: back to the pool, or left with the entrant. Leaving it asked
 * whether somebody had claimed the plot while the contest ran, and returning it did not, so a pool plot a
 * staff command had handed to somebody was reset with the rest and their build came out of it as grass.
 */
final class ContestGroundReturnTest {

    private static final Instant OPENS = Instant.parse("2026-10-05T18:00:00Z");

    private final UUID entrant = UUID.randomUUID();
    private final UUID teammate = UUID.randomUUID();
    private final UUID claimant = UUID.randomUUID();
    private final PlotId handedOut = PlotId.of("creative", 1, 1);
    private final PlotId claimedMeanwhile = PlotId.of("creative", 2, 2);
    private final PlotId outside = PlotId.of("creative", 9, 9);

    private final List<ContestEntry> entries = new ArrayList<>();
    private final Map<PlotId, Plot> rows = new LinkedHashMap<>();
    private final List<PlotId> reset = new ArrayList<>();

    private ContestGroundReturn returning() {
        return new ContestGroundReturn(
                store(),
                plots(),
                worlds(),
                (plot, world, finished) -> {
                    reset.add(plot);
                    finished.accept(true);
                },
                Clock.fixed(OPENS.plus(Duration.ofDays(5)), ZoneOffset.UTC),
                NOPLogger.NOP_LOGGER);
    }

    @Test
    @DisplayName("back to the pool resets the ground it handed out")
    void thePoolIsReset() {
        entries.add(ContestEntry.alone("build-off", handedOut, entrant, OPENS));

        returning().settle(contest(Afterwards.RETURN_TO_THE_POOL));

        assertThat(reset).containsExactly(handedOut);
        assertThat(rows).isEmpty();
    }

    @Test
    @DisplayName("back to the pool leaves a plot somebody claimed meanwhile exactly as it is")
    void aClaimedPlotIsNotReset() {
        entries.add(ContestEntry.alone("build-off", handedOut, entrant, OPENS));
        entries.add(ContestEntry.alone("build-off", claimedMeanwhile, teammate, OPENS));
        rows.put(claimedMeanwhile, Plot.claimedBy(claimedMeanwhile, claimant, OPENS.plus(Duration.ofDays(1))));

        returning().settle(contest(Afterwards.RETURN_TO_THE_POOL));

        assertThat(reset)
                .describedAs("the claimant's build is theirs, and a pool going back is no reason to flatten it")
                .containsExactly(handedOut);
        assertThat(rows.get(claimedMeanwhile)).extracting(Plot::owner).isEqualTo(claimant);
    }

    @Test
    @DisplayName("left with the entrant, the plot goes to whoever entered it and the team builds on it")
    void theEntrantKeepsIt() {
        entries.add(ContestEntry.team("build-off", handedOut, Set.of(entrant, teammate), "Builders", entrant, OPENS));

        returning().settle(contest(Afterwards.LEAVE_WITH_THE_ENTRANT));

        Plot kept = java.util.Objects.requireNonNull(rows.get(handedOut), "the plot was left with nobody");
        assertThat(kept.owner()).isEqualTo(entrant);
        assertThat(kept.may(teammate, TrustGrade.BUILD)).isTrue();
        assertThat(reset).isEmpty();
    }

    @Test
    @DisplayName("an entry on ground the contest did not hand out is not the contest's to touch")
    void outsideThePoolIsLeftAlone() {
        entries.add(ContestEntry.alone("build-off", outside, entrant, OPENS));

        returning().settle(contest(Afterwards.RETURN_TO_THE_POOL));

        assertThat(reset).isEmpty();
    }

    private static ContestSpec contest(Afterwards afterwards) {
        return new ContestSpec(
                "build-off",
                "The Build Off",
                "A lighthouse",
                "",
                false,
                false,
                EntryMode.FRESH_PLOT,
                new FreshPlots("creative", new PlotCoordinates(0, 0), new PlotCoordinates(3, 3), afterwards),
                null,
                0,
                new ContestSchedule(
                        OPENS, Duration.ofHours(24), Duration.ofHours(12), Duration.ofHours(48), Repeat.ONCE),
                new Judging(1.0d, 0.0d, Duration.ofSeconds(60), "", Set.of(), List.of()));
    }

    private static PlotWorlds worlds() {
        PlotWorldSpec creative = Worlds.of("creative");
        return new PlotWorlds() {
            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return creative.world().equals(world) ? Optional.of(creative) : Optional.empty();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return List.of(creative);
            }
        };
    }

    private ContestEntryRepository store() {
        return new ContestEntryRepository() {
            @Override
            public List<ContestEntry> of(String contest) {
                return entries.stream()
                        .filter(entry -> entry.contest().equals(contest))
                        .toList();
            }

            @Override
            public Optional<ContestEntry> entryOf(String contest, UUID player) {
                return of(contest).stream()
                        .filter(entry -> entry.isBuiltBy(player))
                        .findFirst();
            }

            @Override
            public Optional<ContestEntry> entryOn(PlotId plot) {
                return entries.stream()
                        .filter(entry -> entry.plot().equals(plot))
                        .findFirst();
            }

            @Override
            public void save(ContestEntry entry) {
                entries.add(entry);
            }

            @Override
            public void remove(String contest, PlotId plot) {
                entries.removeIf(
                        entry -> entry.contest().equals(contest) && entry.plot().equals(plot));
            }

            @Override
            public void forget(String contest) {
                entries.removeIf(entry -> entry.contest().equals(contest));
            }
        };
    }

    private PlotRepository plots() {
        return new PlotRepository() {
            @Override
            public Optional<Plot> find(PlotId id) {
                return Optional.ofNullable(rows.get(id));
            }

            @Override
            public List<Plot> named(String name) {
                return List.of();
            }

            @Override
            public List<Plot> all() {
                return List.copyOf(rows.values());
            }

            @Override
            public List<Plot> ownedBy(UUID ownerId) {
                return List.of();
            }

            @Override
            public int countIn(UUID ownerId, String world) {
                return 0;
            }

            @Override
            public int countEverywhere(UUID ownerId) {
                return 0;
            }

            @Override
            public void save(Plot saved) {
                rows.put(saved.id(), saved);
            }

            @Override
            public void delete(PlotId id) {
                rows.remove(id);
            }
        };
    }
}
