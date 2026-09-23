package com.uxplima.plots.adapter.outbound.snapshot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
 * A snapshot is written once, read once and deleted, and the read has to give back exactly what the write
 * was given. Everything else here is about not filling a disk.
 */
final class SnapshotFilesTest {

    private static final PlotId PLOT = PlotId.of("creative", -3, 5);
    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");
    private static final PlotBounds BOUNDS = new PlotBounds(0, 0, 3, 3);

    /** A cap of {@code many} for each kind, which is what every test here that does not care wants. */
    private static SnapshotFiles.Caps keeping(int many) {
        return new SnapshotFiles.Caps(many, many);
    }

    @Test
    @DisplayName("what was written reads back as the same snapshot")
    void theroundTripHolds(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        BlockSnapshot written = mixed();

        String name = files.write(PLOT, written, NOW, SnapshotKind.TAKEN, keeping(5));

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

        String name = files.write(PLOT, builder.build(), NOW, SnapshotKind.TAKEN, keeping(5));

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
        files.write(PLOT, mixed(), NOW, SnapshotKind.TAKEN, keeping(5));
        files.write(PLOT, mixed(), NOW.plusSeconds(60L), SnapshotKind.TAKEN, keeping(5));

        List<SnapshotFiles.Stored> held = files.list(PLOT);

        assertThat(held).hasSize(2);
        assertThat(held.get(0).takenAt()).isEqualTo(NOW.plusSeconds(60L));
    }

    @Test
    @DisplayName("the cap drops the oldest rather than refusing the newest")
    void thecapDropsTheOldest(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        for (int minute = 0; minute < 5; minute++) {
            files.write(PLOT, mixed(), NOW.plusSeconds(minute * 60L), SnapshotKind.TAKEN, keeping(3));
        }

        List<SnapshotFiles.Stored> held = files.list(PLOT);

        assertThat(held).hasSize(3);
        assertThat(held.get(0).takenAt()).isEqualTo(NOW.plusSeconds(240L));
        assertThat(held.get(2).takenAt()).isEqualTo(NOW.plusSeconds(120L));
    }

    @Test
    @DisplayName("a run of forced pictures never drops one somebody asked for")
    void aforcedRunLeavesTheGoodOnesAlone(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        for (int minute = 0; minute < 3; minute++) {
            files.write(PLOT, mixed(), NOW.plusSeconds(minute * 60L), SnapshotKind.TAKEN, keeping(3));
        }

        for (int minute = 10; minute < 30; minute++) {
            files.write(PLOT, mixed(), NOW.plusSeconds(minute * 60L), SnapshotKind.FORCED, keeping(3));
        }

        assertThat(files.list(PLOT).stream()
                        .filter(stored -> stored.kind() == SnapshotKind.TAKEN)
                        .toList())
                .describedAs("counted together, twenty resets leave a folder of pictures of an empty plot"
                        + " and nothing else. The one worth having is the one the cap throws away")
                .hasSize(3);
    }

    @Test
    @DisplayName("the forced ones still cap themselves, or a busy plot fills the disk")
    void theforcedOnesCapThemselves(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        for (int minute = 0; minute < 20; minute++) {
            files.write(
                    PLOT, mixed(), NOW.plusSeconds(minute * 60L), SnapshotKind.FORCED, new SnapshotFiles.Caps(5, 2));
        }

        assertThat(files.list(PLOT))
                .describedAs("apart is not the same as unlimited")
                .hasSize(2);
    }

    @Test
    @DisplayName("which kind a picture is comes back off its name")
    void thekindReadsBack(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        files.write(PLOT, mixed(), NOW, SnapshotKind.FORCED, keeping(5));
        files.write(PLOT, mixed(), NOW.plusSeconds(60L), SnapshotKind.TAKEN, keeping(5));

        assertThat(files.list(PLOT))
                .extracting(SnapshotFiles.Stored::kind)
                .containsExactly(SnapshotKind.TAKEN, SnapshotKind.FORCED);
    }

    @Test
    @DisplayName("a file whose name says nothing is kept rather than dropped")
    void anunmarkedNameIsTheSafeKind(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        files.write(PLOT, mixed(), NOW, SnapshotKind.TAKEN, keeping(5));
        Path file = folder.resolve(PLOT.asFileName()).resolve("999.snapshot");
        Files.copy(
                folder.resolve(PLOT.asFileName())
                        .resolve(files.list(PLOT).get(0).name() + ".snapshot"),
                file);

        assertThat(files.list(PLOT))
                .filteredOn(stored -> stored.name().equals("999"))
                .describedAs("a picture kept by mistake costs an operator some disk. One dropped by"
                        + " mistake costs somebody their build, so an unreadable name reads as the kind"
                        + " nothing automatic may touch")
                .singleElement()
                .satisfies(stored -> assertThat(stored.kind()).isEqualTo(SnapshotKind.TAKEN));
    }

    @Test
    @DisplayName("one plot's snapshots are not another's")
    void oneplotIsNotAnother(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        files.write(PLOT, mixed(), NOW, SnapshotKind.TAKEN, keeping(5));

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
        files.write(PLOT, mixed(), NOW, SnapshotKind.TAKEN, keeping(5));

        files.forget(PLOT);

        assertThat(files.list(PLOT)).isEmpty();
        try (java.util.stream.Stream<Path> left = Files.list(folder)) {
            assertThat(left.toList()).isEmpty();
        }
    }

    @Test
    @DisplayName("a picture of a merged build reads back as every piece it was written with")
    void asetReadsBackWhole(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        BlockSnapshot road = strip();

        String name = files.writeSet(PLOT, List.of(mixed(), road), NOW, SnapshotKind.TAKEN, keeping(5));

        assertThat(files.readSet(PLOT, name)).contains(List.of(mixed(), road));
        assertThat(files.list(PLOT)).describedAs("one picture, listed once").hasSize(1);
        assertThatThrownBy(() -> files.read(PLOT, name))
                .describedAs("read as one picture it would put back one square and say the build was restored")
                .isInstanceOf(IOException.class);
    }

    @Test
    @DisplayName("a picture of one plot reads as a set of one")
    void oneIsASetOfOne(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);

        String name = files.write(PLOT, mixed(), NOW, SnapshotKind.TAKEN, keeping(5));

        assertThat(files.readSet(PLOT, name)).contains(List.of(mixed()));
    }

    @Test
    @DisplayName("a file written in a format this release does not read is refused rather than misread")
    void anunknownFormatIsRefused(@TempDir Path folder) throws IOException {
        SnapshotFiles files = new SnapshotFiles(folder);
        String name = files.write(PLOT, mixed(), NOW, SnapshotKind.TAKEN, keeping(5));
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

    /** A second piece somewhere else, the shape of the road between two plots. */
    private static BlockSnapshot strip() {
        SnapshotBuilder builder = new SnapshotBuilder(new PlotBounds(8, 0, 9, 7), 0, 3);
        for (long block = 0; block < builder.expected(); block++) {
            builder.accept(block % 2 == 0 ? "GRAVEL" : "AIR");
        }
        return builder.build();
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
