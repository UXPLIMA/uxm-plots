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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A snapshot is written once, read once and deleted, and the read has to give back exactly what the write
 * was given. Everything else here is about not filling a disk.
 */
final class SnapshotFilesTest {

    private static final PlotId PLOT = PlotId.of("creative", -3, 5);
    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");
    private static final PlotBounds BOUNDS = new PlotBounds(0, 0, 3, 3);

    @Test
    @DisplayName("what was written reads back as the same snapshot")
    void theroundTripHolds(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        BlockSnapshot written = mixed();

        String name = files.write(PLOT, written, NOW, 5);

        assertThat(files.read(PLOT, name)).contains(written);
    }

    @Test
    @DisplayName("a snapshot of one material is far smaller than the blocks it holds")
    void itcompresses(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        SnapshotBuilder builder = new SnapshotBuilder(new PlotBounds(0, 0, 63, 63), 0, 63);
        for (long block = 0; block < builder.expected(); block++) {
            builder.accept("AIR");
        }

        String name = files.write(PLOT, builder.build(), NOW, 5);

        long bytes = files.list(PLOT).get(0).bytes();
        assertThat(bytes)
                .describedAs("a quarter of a million blocks of air should not be a large file")
                .isLessThan(1024L);
        assertThat(files.read(PLOT, name)).isPresent();
    }

    @Test
    @DisplayName("the list comes back newest first")
    void thelistIsNewestFirst(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        files.write(PLOT, mixed(), NOW, 5);
        files.write(PLOT, mixed(), NOW.plusSeconds(60L), 5);

        List<SnapshotFiles.Stored> held = files.list(PLOT);

        assertThat(held).hasSize(2);
        assertThat(held.get(0).takenAt()).isEqualTo(NOW.plusSeconds(60L));
    }

    @Test
    @DisplayName("the cap drops the oldest rather than refusing the newest")
    void thecapDropsTheOldest(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        for (int minute = 0; minute < 5; minute++) {
            files.write(PLOT, mixed(), NOW.plusSeconds(minute * 60L), 3);
        }

        List<SnapshotFiles.Stored> held = files.list(PLOT);

        assertThat(held).hasSize(3);
        assertThat(held.get(0).takenAt()).isEqualTo(NOW.plusSeconds(240L));
        assertThat(held.get(2).takenAt()).isEqualTo(NOW.plusSeconds(120L));
    }

    @Test
    @DisplayName("one plot's snapshots are not another's")
    void oneplotIsNotAnother(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        files.write(PLOT, mixed(), NOW, 5);

        assertThat(files.list(PlotId.of("creative", 0, 0))).isEmpty();
        assertThat(files.list(PLOT)).hasSize(1);
    }

    @Test
    @DisplayName("a plot with no snapshots is an empty list rather than an error")
    void nosnapshotsIsAnEmptyList(@TempDir Path folder) {
        assertThat(new SnapshotFiles(folder).list(PLOT)).isEmpty();
    }

    @Test
    @DisplayName("a name nobody wrote reads back as nothing")
    void anunknownNameIsEmpty(@TempDir Path folder) throws IOException {
        assertThat(new SnapshotFiles(folder).read(PLOT, "nonsense")).isEmpty();
    }

    @Test
    @DisplayName("forgetting a plot takes its folder with it")
    void forgettingTakesTheFolder(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        files.write(PLOT, mixed(), NOW, 5);

        files.forget(PLOT);

        assertThat(files.list(PLOT)).isEmpty();
        try (java.util.stream.Stream<Path> left = Files.list(folder)) {
            assertThat(left.toList()).isEmpty();
        }
    }

    @Test
    @DisplayName("a file written in a format this release does not read is refused rather than misread")
    void anunknownFormatIsRefused(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        String name = files.write(PLOT, mixed(), NOW, 5);
        Path file = folder.resolve(PLOT.asFileName()).resolve(name + ".snapshot");
        byte[] bytes = Files.readAllBytes(file);
        // The first field is the format, and it is the first four bytes of the gzipped body, so the whole
        // file is rewritten with a number this release does not know.
        Files.write(file, corruptFormat(bytes));

        assertThat(catchingIo(() -> files.read(PLOT, name)))
                .describedAs("reading it as though it were ours would restore a plot from nonsense")
                .isTrue();
    }

    private static byte[] corruptFormat(byte[] original) throws IOException {
        byte[] body;
        try (java.util.zip.GZIPInputStream in =
                new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(original))) {
            body = in.readAllBytes();
        }
        body[3] = 99;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.util.zip.GZIPOutputStream gzip = new java.util.zip.GZIPOutputStream(out)) {
            gzip.write(body);
        }
        return out.toByteArray();
    }

    private static boolean catchingIo(IoCall call) {
        try {
            call.run();
            return false;
        } catch (IOException expected) {
            return true;
        }
    }

    @FunctionalInterface
    private interface IoCall {
        void run() throws IOException;
    }

    /** A snapshot with several runs, so the round trip is not proved by one. */
    private static BlockSnapshot mixed() {
        SnapshotBuilder builder = new SnapshotBuilder(BOUNDS, 0, 3);
        long blocks = builder.expected();
        for (long block = 0; block < blocks; block++) {
            builder.accept(
                    switch ((int) (block % 3)) {
                        case 0 -> "AIR";
                        case 1 -> "STONE";
                        default -> "DIRT";
                    });
        }
        return builder.build();
    }
}
