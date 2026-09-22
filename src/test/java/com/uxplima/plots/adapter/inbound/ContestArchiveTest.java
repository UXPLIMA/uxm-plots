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
                (where, world, whenTaken, whenDone) -> {
                    if (worldGone) {
                        return Optional.empty();
                    }
                    taken = whenTaken;
                    done = whenDone;
                    return Optional.of(1);
                },
                worlds(),
                new DirectScheduler(),
                Clock.fixed(CLOSED, ZoneOffset.UTC),
                NOPLogger.NOP_LOGGER);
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
