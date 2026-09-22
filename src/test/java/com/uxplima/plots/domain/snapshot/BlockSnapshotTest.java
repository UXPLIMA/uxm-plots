package com.uxplima.plots.domain.snapshot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.work.BlockCursor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A snapshot is written in the order the cursor walks and read back by arithmetic, so the two have to
 * agree. The round trip is what holds them together: change one without the other and every restored block
 * comes back from the wrong place, which is invisible in any test that does not walk the whole plot.
 */
final class BlockSnapshotTest {

    private final PlotBounds bounds = new PlotBounds(-2, -2, 1, 1);

    @Test
    @DisplayName("what was written comes back from the same place")
    void theroundTripHolds() {
        List<String> written = new ArrayList<>();
        SnapshotBuilder builder = new SnapshotBuilder(bounds, -1, 2);

        BlockCursor cursor = new BlockCursor(bounds, -1, 2);
        while (!cursor.finished()) {
            String material = materialFor(cursor.x(), cursor.y(), cursor.z());
            builder.accept(material);
            written.add(material);
            cursor.step();
        }
        BlockSnapshot snapshot = builder.build();

        BlockCursor reading = new BlockCursor(bounds, -1, 2);
        int at = 0;
        while (!reading.finished()) {
            assertThat(snapshot.materialAt(reading.x(), reading.y(), reading.z()))
                    .describedAs(reading.x() + ":" + reading.y() + ":" + reading.z())
                    .contains(written.get(at));
            reading.step();
            at++;
        }
        assertThat(at).isEqualTo(written.size());
    }

    @Test
    @DisplayName("a plot of one material is one run")
    void onematerialIsOneRun() {
        SnapshotBuilder builder = new SnapshotBuilder(bounds, 0, 0);
        for (long block = 0; block < builder.expected(); block++) {
            builder.accept("AIR");
        }

        BlockSnapshot snapshot = builder.build();

        assertThat(snapshot.runs()).isEqualTo(1);
        assertThat(snapshot.palette()).containsExactly("AIR");
        assertThat(snapshot.blocks()).isEqualTo(16L);
    }

    @Test
    @DisplayName("a position outside the plot answers empty rather than the nearest block")
    void outsideThePlotIsEmpty() {
        BlockSnapshot snapshot = filled("STONE", 0, 0);

        assertThat(snapshot.materialAt(99, 0, 0)).isEmpty();
        assertThat(snapshot.materialAt(0, 5, 0)).isEmpty();
        assertThat(snapshot.materialAt(0, 0, 0)).contains("STONE");
    }

    @Test
    @DisplayName("a snapshot that does not cover the plot is refused rather than half built")
    void ahalfReadSnapshotIsRefused() {
        SnapshotBuilder builder = new SnapshotBuilder(bounds, 0, 0);
        builder.accept("STONE");

        assertThatThrownBy(builder::build).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("runs that do not add up to the plot are refused")
    void runsMustCoverThePlot() {
        assertThatThrownBy(() -> new BlockSnapshot(bounds, 0, 0, List.of("STONE"), new int[] {0}, new int[] {15}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a run naming a material the palette does not hold is refused")
    void amaterialOutsideThePaletteIsRefused() {
        assertThatThrownBy(() -> new BlockSnapshot(bounds, 0, 0, List.of("STONE"), new int[] {1}, new int[] {16}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("the arrays it hands back are copies, so nobody can change a snapshot after it is taken")
    void thearraysAreCopies() {
        BlockSnapshot snapshot = filled("STONE", 0, 0);

        snapshot.runLengths()[0] = 99;
        snapshot.runMaterials()[0] = 99;

        assertThat(snapshot.materialAt(0, 0, 0)).contains("STONE");
    }

    @Test
    @DisplayName("two snapshots of the same plot are equal")
    void equalityIsByContent() {
        assertThat(filled("STONE", 0, 0)).isEqualTo(filled("STONE", 0, 0));
        assertThat(filled("STONE", 0, 0)).isNotEqualTo(filled("DIRT", 0, 0));
    }

    private BlockSnapshot filled(String material, int lowestY, int highestY) {
        SnapshotBuilder builder = new SnapshotBuilder(bounds, lowestY, highestY);
        for (long block = 0; block < builder.expected(); block++) {
            builder.accept(material);
        }
        return builder.build();
    }

    /** Something that changes often enough to make several runs and is worked out from the position. */
    private static String materialFor(int x, int y, int z) {
        int sum = Math.floorMod(x + y + z, 3);
        return switch (sum) {
            case 0 -> "AIR";
            case 1 -> "STONE";
            default -> "DIRT";
        };
    }

    @Test
    @DisplayName("a run stops where the world does, so one chunk can be read without the one beside it")
    void arunStopsAtAChunkLine() {
        // Two chunks across and two down, every block the same material. Without the cut this is one run.
        com.uxplima.plots.domain.PlotBounds across = new com.uxplima.plots.domain.PlotBounds(0, 0, 31, 31);
        SnapshotBuilder builder = new SnapshotBuilder(across, 0, 0);
        for (int chunkX = 0; chunkX < 2; chunkX++) {
            for (int chunkZ = 0; chunkZ < 2; chunkZ++) {
                builder.newChunk();
                for (int block = 0; block < 16 * 16; block++) {
                    builder.accept("STONE");
                }
            }
        }

        BlockSnapshot snapshot = builder.build();

        assertThat(snapshot.runs())
                .describedAs("a run reaching across a chunk line cannot be read without the chunk next to"
                        + " it, so a picture of one chunk, or a restore of one, needs the file cut where"
                        + " the world is")
                .isEqualTo(4);
        assertThat(snapshot.materialAt(0, 0, 0)).contains("STONE");
        assertThat(snapshot.materialAt(31, 0, 31)).contains("STONE");
    }
}
