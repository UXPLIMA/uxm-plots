package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.uxplima.plots.adapter.outbound.snapshot.ArchiveFiles;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.application.port.ArchiveRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import com.uxplima.plots.domain.contest.ContestResult;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotBuilder;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.helpers.NOPLogger;

/**
 * The archive holds a build still for exactly as long as it is photographing it.
 *
 * <p>The contest freeze keeps a winning build frozen while the archive is taking its picture, which closes
 * the gap between judging closing and the picture being taken. The hold that closes it has to end: a hold
 * that was never let go would be a winning build its owner could never touch again.
 */
final class ContestArchiveTest {

    private static final Instant CLOSED = Instant.parse("2026-10-07T06:00:00Z");

    @TempDir
    Path folder;

    private final PlotId plot = PlotId.of("creative", 1, 2);
    private final List<ArchivedBuild> kept = new ArrayList<>();

    /** The picture asked for, held so the test decides when it is taken and when the job ends. */
    private Consumer<BlockSnapshot> taken = snapshot -> {};

    private Consumer<PlotWorkQueue.Outcome> done = outcome -> {};

    private boolean worldGone;

    private ContestArchive archive() {
        return new ContestArchive(
                store(),
                new ArchiveFiles(folder),
                (where, piece, world, whenTaken, whenDone) -> {
                    if (worldGone) {
                        return Optional.empty();
                    }
                    if (where.equals(broken)) {
                        throw new IllegalStateException("the region refused the walk");
                    }
                    pieces.add(piece);
                    taken = whenTaken;
                    done = whenDone;
                    takings.add(whenTaken);
                    endings.add(whenDone);
                    return Optional.of(1);
                },
                worlds(),
                new DirectScheduler(),
                Clock.fixed(CLOSED, ZoneOffset.UTC),
                NOPLogger.NOP_LOGGER,
                square -> square.equals(plot) ? squares : Set.of(square));
    }

    /** The rectangles asked for, and each one's callbacks, in the order they were asked for. */
    private final List<PlotBounds> pieces = new ArrayList<>();

    private final List<Consumer<BlockSnapshot>> takings = new ArrayList<>();
    private final List<Consumer<PlotWorkQueue.Outcome>> endings = new ArrayList<>();

    /** A plot whose picture throws when it is asked for, which a test sets. */
    private PlotId broken = PlotId.of("nowhere", 0, 0);

    @Test
    @DisplayName("a place whose picture throws does not stop the places after it from being kept")
    void aFailedPlaceKeepsTheRest() {
        broken = plot;
        PlotId second = PlotId.of("creative", 5, 5);
        ContestArchive archive = archive();

        archive.keep(
                contest(),
                List.of(
                        winner(),
                        new ContestResult("build-off", 2, second, Set.of(UUID.randomUUID()), null, 4.0d, 9, CLOSED)));

        assertThat(archive.photographing(plot))
                .describedAs("the one that threw is let go")
                .isEmpty();
        assertThat(archive.photographing(second))
                .describedAs("and the second place is being photographed all the same")
                .contains("build-off");
    }

    /** The winner's squares, the one plot unless a test merges it. */
    private Set<PlotId> squares = Set.of(plot);

    @Test
    @DisplayName("a merged winner is kept whole, and held until the last piece of it is read")
    void aMergedWinnerIsKeptWhole() throws java.io.IOException {
        squares = Set.of(plot, PlotId.of("creative", 2, 2));
        ContestArchive archive = archive();

        archive.keep(contest(), List.of(winner()));
        assertThat(pieces).describedAs("both plots and the road between them").hasSize(3);
        for (int index = 0; index < 2; index++) {
            takings.get(index).accept(picture(pieces.get(index)));
            endings.get(index).accept(new PlotWorkQueue.Outcome(plot, 1, 0, true));
        }
        assertThat(archive.photographing(plot))
                .describedAs("a piece is still being read")
                .contains("build-off");

        takings.get(2).accept(picture(pieces.get(2)));
        endings.get(2).accept(new PlotWorkQueue.Outcome(plot, 1, 0, true));

        assertThat(archive.photographing(plot)).isEmpty();
        assertThat(kept).hasSize(1);
        assertThat(new ArchiveFiles(folder).readSet(plot, kept.get(0).file()))
                .hasValueSatisfying(set -> assertThat(set).hasSize(3));
    }

    /** A picture of air over a rectangle, one block high. */
    private static BlockSnapshot picture(PlotBounds bounds) {
        SnapshotBuilder builder = new SnapshotBuilder(bounds, 0, 0);
        for (long block = 0; block < builder.expected(); block++) {
            builder.accept("AIR");
        }
        return builder.build();
    }

    @Test
    @DisplayName("holds the plot from the moment the picture is asked for until the job ends, and keeps the row")
    void holdsForThePicture() {
        ContestArchive archive = archive();

        archive.keep(contest(), List.of(winner()));
        assertThat(archive.photographing(plot)).contains("build-off");

        taken.accept(oneBlock());
        done.accept(new PlotWorkQueue.Outcome(plot, 1, 0, true));

        assertThat(archive.photographing(plot))
                .describedAs("let go once the picture is taken, so the owner has their plot back")
                .isEmpty();
        assertThat(kept)
                .singleElement()
                .satisfies(build -> assertThat(build.place()).isEqualTo(1));
    }

    @Test
    @DisplayName("lets go of a picture that did not finish, and keeps no row for it")
    void letsGoOfAFailure() {
        ContestArchive archive = archive();

        archive.keep(contest(), List.of(winner()));
        done.accept(new PlotWorkQueue.Outcome(plot, 0, 0, false));

        assertThat(archive.photographing(plot)).isEmpty();
        assertThat(kept).isEmpty();
    }

    @Test
    @DisplayName("holds nothing when the picture could not even be asked for")
    void holdsNothingWithoutAWorld() {
        worldGone = true;
        ContestArchive archive = archive();

        archive.keep(contest(), List.of(winner()));

        assertThat(archive.photographing(plot)).isEmpty();
    }

    private ContestResult winner() {
        return new ContestResult("build-off", 1, plot, Set.of(UUID.randomUUID()), null, 4.5d, 12, CLOSED);
    }

    private static BlockSnapshot oneBlock() {
        SnapshotBuilder builder = new SnapshotBuilder(new PlotBounds(0, 0, 0, 0), 0, 0);
        builder.accept("STONE");
        return builder.build();
    }

    private static ContestSpec contest() {
        return new ContestSpec(
                "build-off",
                "The Build Off",
                "A lighthouse",
                "",
                false,
                false,
                EntryMode.OWN_PLOT,
                null,
                null,
                0,
                new ContestSchedule(
                        CLOSED.minus(Duration.ofHours(132)),
                        Duration.ofHours(72),
                        Duration.ofHours(12),
                        Duration.ofHours(48),
                        Repeat.ONCE),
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

    private ArchiveRepository store() {
        return new ArchiveRepository() {
            @Override
            public List<ArchivedBuild> all() {
                return List.copyOf(kept);
            }

            @Override
            public Optional<ArchivedBuild> at(String contest, int place) {
                return kept.stream()
                        .filter(build -> build.contest().equals(contest) && build.place() == place)
                        .findFirst();
            }

            @Override
            public void keep(ArchivedBuild build) {
                kept.add(build);
            }
        };
    }
}
