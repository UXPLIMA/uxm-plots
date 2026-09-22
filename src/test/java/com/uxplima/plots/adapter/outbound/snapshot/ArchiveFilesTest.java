package com.uxplima.plots.adapter.outbound.snapshot;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotBuilder;
import com.uxplima.plots.domain.snapshot.SnapshotKind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A winning build is kept for good, which means two things that a plot's snapshots are not.
 *
 * <p>It is never dropped to make room, and it is not under the folder that a plot's history is deleted by
 * deleting. Both are checked below against the real writer rather than a description of it, because both
 * failures are silent: nobody finds out that the archive was emptied until a year later, when somebody
 * opens the hall of fame.
 */
final class ArchiveFilesTest {

    private static final PlotId PLOT = PlotId.of("creative", -3, 5);
    private static final Instant NOW = Instant.parse("2026-09-22T12:00:00Z");
    private static final PlotBounds BOUNDS = new PlotBounds(0, 0, 3, 3);

    @Test
    @DisplayName("what was kept reads back as the same build")
    void theroundTripHolds(@TempDir Path folder) throws IOException {
        ArchiveFiles archive = new ArchiveFiles(folder);
        BlockSnapshot won = mixed("STONE");

        String name = archive.keep(PLOT, won, NOW);

        assertThat(archive.read(PLOT, name)).contains(won);
    }

    @Test
    @DisplayName("nothing is ever dropped to make room")
    void nothingIsDropped(@TempDir Path folder) throws IOException {
        ArchiveFiles archive = new ArchiveFiles(folder);

        // Nine of them, on one plot, which is a plot that won nine contests. A plot's own snapshots keep
        // the last few and drop the rest, and the one that falls off a plot somebody keeps building on is
        // exactly the build that won.
        for (int contest = 0; contest < 9; contest++) {
            archive.keep(PLOT, mixed("STONE"), NOW.plusSeconds(contest * 86_400L));
        }

        assertThat(filesUnder(folder)).hasSize(9);
    }

    @Test
    @DisplayName("deleting a plot's history leaves the archive standing")
    void thearchiveOutlivesThePlot(@TempDir Path root) throws IOException {
        Path snapshots = root.resolve("snapshots");
        Path archived = root.resolve("archive");
        SnapshotFiles history = new SnapshotFiles(snapshots);
        ArchiveFiles archive = new ArchiveFiles(archived);
        history.write(PLOT, mixed("DIRT"), NOW, SnapshotKind.TAKEN, new SnapshotFiles.Caps(5, 5));
        String kept = archive.keep(PLOT, mixed("STONE"), NOW);

        // What an abandon, a staff delete and a take-back all do.
        history.forget(PLOT);

        assertThat(filesUnder(snapshots)).isEmpty();
        assertThat(archive.read(PLOT, kept))
                .describedAs("the archive is a different root, so the line that deletes a plot's history"
                        + " cannot reach it")
                .isPresent();
    }

    @Test
    @DisplayName("two contests won on one plot are two files")
    void twoWinsAreTwoFiles(@TempDir Path folder) throws IOException {
        ArchiveFiles archive = new ArchiveFiles(folder);

        String spring = archive.keep(PLOT, mixed("STONE"), NOW);
        String autumn = archive.keep(PLOT, mixed("DIRT"), NOW.plusSeconds(86_400));

        assertThat(spring).isNotEqualTo(autumn);
        assertThat(archive.read(PLOT, spring)).isPresent();
        assertThat(archive.read(PLOT, autumn)).isPresent();
    }

    @Test
    @DisplayName("a build that was never kept reads back as nothing")
    void nothingKept(@TempDir Path folder) throws IOException {
        assertThat(new ArchiveFiles(folder).read(PLOT, "2026-09-22-120000")).isEmpty();
    }

    /** Every file anywhere under a folder, which is what counting an archive means. */
    private static List<Path> filesUnder(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (java.util.stream.Stream<Path> walk = Files.walk(folder)) {
            return walk.filter(Files::isRegularFile).toList();
        }
    }

    private static BlockSnapshot mixed(String second) {
        SnapshotBuilder builder = new SnapshotBuilder(BOUNDS, 0, 3);
        long blocks = builder.expected();
        for (long block = 0; block < blocks; block++) {
            builder.accept(block % 2 == 0 ? "AIR" : second);
        }
        return builder.build();
    }
}
