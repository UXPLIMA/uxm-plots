package com.uxplima.plots.adapter.outbound.snapshot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.List;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A picture reads back as it was written, and a damaged one fails as a file that will not open.
 *
 * <p>A damaged file is an ordinary thing on a server that has been killed mid write. It used to fail three ways a
 * reader did not catch: a count claiming two billion runs asked for sixteen gigabytes and ran the server out of
 * memory, a negative count threw an argument error, and runs that did not cover the area threw the domain's own
 * refusal. None of them was the unreadable file a restore catches, so a restore of a damaged picture stopped
 * silently on its lane. Every one is an {@link IOException} now.
 */
final class SnapshotFormatTest {

    private static final PlotId PLOT = PlotId.of("creative", 1, 2);
    private static final PlotBounds AREA = new PlotBounds(0, 0, 3, 3);
    private static final Instant TAKEN = Instant.parse("2026-09-23T12:00:00Z");

    @Test
    @DisplayName("one picture and a set of two read back exactly as they were written")
    void aPictureRoundTrips() throws IOException {
        BlockSnapshot one = picture();
        BlockSnapshot other = new BlockSnapshot(
                new PlotBounds(4, 0, 7, 3), 0, 0, List.of("GRASS_BLOCK"), new int[] {0}, new int[] {16});

        ByteArrayOutputStream single = new ByteArrayOutputStream();
        SnapshotFormat.write(new DataOutputStream(single), PLOT, one, TAKEN);
        ByteArrayOutputStream set = new ByteArrayOutputStream();
        SnapshotFormat.writeSet(new DataOutputStream(set), PLOT, List.of(one, other), TAKEN);

        assertThat(SnapshotFormat.read(in(single.toByteArray())))
                .usingRecursiveComparison()
                .isEqualTo(one);
        assertThat(SnapshotFormat.readSet(in(set.toByteArray())))
                .usingRecursiveFieldByFieldElementComparator()
                .containsExactly(one, other);
    }

    @Test
    @DisplayName("a picture over two chunks is written in one section each, a run across the line is cut, and every"
            + " block reads back where it was")
    void aPictureIsCutAtChunkLines() throws IOException {
        // x 8 to 23 is two chunks, eight columns in each. One run of stone crosses the line at x 16.
        PlotBounds across = new PlotBounds(8, 0, 23, 1);
        BlockSnapshot written =
                new BlockSnapshot(across, 0, 0, List.of("STONE", "AIR"), new int[] {0, 1}, new int[] {20, 12});

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        SnapshotFormat.write(new DataOutputStream(bytes), PLOT, written, TAKEN);
        BlockSnapshot read = SnapshotFormat.read(in(bytes.toByteArray()));

        assertThat(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())).readInt())
                .describedAs("the format written now")
                .isEqualTo(3);
        assertThat(read.runs())
                .describedAs("the stone run is cut at the chunk line")
                .isEqualTo(3);
        for (int x = 8; x <= 23; x++) {
            for (int z = 0; z <= 1; z++) {
                assertThat(read.materialAt(x, 0, z)).isEqualTo(written.materialAt(x, 0, z));
            }
        }
    }

    @Test
    @DisplayName("one damaged byte in a section is refused, and the chunk it is in is named")
    void aDamagedSectionIsNamed() throws IOException {
        BlockSnapshot written = new BlockSnapshot(
                new PlotBounds(8, 0, 23, 1), 0, 0, List.of("STONE", "AIR"), new int[] {0, 1}, new int[] {20, 12});
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        SnapshotFormat.write(new DataOutputStream(bytes), PLOT, written, TAKEN);
        byte[] damaged = bytes.toByteArray();
        // The material of the second chunk's last run, air turned into stone: the counts all still add up, so only the
        // section's checksum can tell.
        damaged[damaged.length - 5] ^= 0x01;

        assertThatThrownBy(() -> SnapshotFormat.read(in(damaged)))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("chunk 1,0");
    }

    @Test
    @DisplayName("a count claiming two billion runs ends at the end of the file, not in running out of memory")
    void aHugeCountIsNotBelieved() {
        byte[] damaged = pieceWith(List.of("STONE"), Integer.MAX_VALUE);

        assertThatThrownBy(() -> SnapshotFormat.read(in(damaged))).isInstanceOf(IOException.class);
    }

    @Test
    @DisplayName("a negative count is a damaged file")
    void aNegativeCountIsDamage() {
        byte[] damaged = pieceWith(List.of("STONE"), -3);

        assertThatThrownBy(() -> SnapshotFormat.read(in(damaged)))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("-3");
    }

    @Test
    @DisplayName("runs that do not cover the area are a damaged file, not an argument error")
    void aWrongShapeIsDamage() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream data = new DataOutputStream(bytes);
        header(data);
        data.writeInt(1);
        data.writeUTF("STONE");
        data.writeInt(1);
        data.writeInt(0);
        data.writeInt(7);

        assertThatThrownBy(() -> SnapshotFormat.read(in(bytes.toByteArray())))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("damaged");
    }

    @Test
    @DisplayName("a file from a later release is refused rather than misread")
    void aLaterFormatIsRefused() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new DataOutputStream(bytes).writeInt(9);

        assertThatThrownBy(() -> SnapshotFormat.read(in(bytes.toByteArray())))
                .isInstanceOf(IOException.class)
                .hasMessageContaining("format 9");
    }

    /** A 4 by 4 area one block high: ten stone and six air. */
    private static BlockSnapshot picture() {
        return new BlockSnapshot(AREA, 0, 0, List.of("STONE", "AIR"), new int[] {0, 1}, new int[] {10, 6});
    }

    /** A first-format file whose one piece claims this many runs and then ends. */
    private static byte[] pieceWith(List<String> palette, int runs) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream data = new DataOutputStream(bytes);
            header(data);
            data.writeInt(palette.size());
            for (String material : palette) {
                data.writeUTF(material);
            }
            data.writeInt(runs);
            return bytes.toByteArray();
        } catch (IOException impossible) {
            throw new AssertionError(impossible);
        }
    }

    /** The format, the plot, the time and the area of one piece, up to its palette. */
    private static void header(DataOutputStream data) throws IOException {
        data.writeInt(1);
        data.writeUTF(PLOT.world());
        data.writeInt(PLOT.x());
        data.writeInt(PLOT.z());
        data.writeLong(TAKEN.toEpochMilli());
        data.writeInt(AREA.minX());
        data.writeInt(AREA.minZ());
        data.writeInt(AREA.maxX());
        data.writeInt(AREA.maxZ());
        data.writeInt(0);
        data.writeInt(0);
    }

    private static DataInputStream in(byte[] bytes) {
        return new DataInputStream(new ByteArrayInputStream(bytes));
    }
}
