package com.uxplima.plots.domain.snapshot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.uxplima.plots.domain.PlotBounds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Showing a build somewhere other than where it was made.
 *
 * <p>Every case below is a way of putting it down wrong, and each of them is invisible in a test that only
 * checks that blocks arrived. A build pasted one block off reads as a build with a crooked wall. A build
 * pasted at the height it was read at is sixty four blocks in the air or buried under the floor. A build
 * read from the wrong corner is a mirror of itself.
 */
final class MovedSnapshotTest {

    /** A four by four plot with a distinct block in one corner, so a wrong corner is visible. */
    private static BlockSnapshot marked(PlotBounds bounds, int lowestY, int highestY) {
        SnapshotBuilder builder = new SnapshotBuilder(bounds, lowestY, highestY);
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                for (int y = lowestY; y <= highestY; y++) {
                    builder.accept(nameOf(x - bounds.minX(), y - lowestY, z - bounds.minZ()));
                }
            }
        }
        return builder.build();
    }

    /** What sits at one offset inside the original, spelled out so a shift reads as a different word. */
    private static String nameOf(int x, int y, int z) {
        return "AT_" + x + "_" + y + "_" + z;
    }

    @Nested
    @DisplayName("the corner")
    final class Corner {

        @Test
        @DisplayName("is where the build starts, whatever the coordinates were")
        void anchored() {
            BlockSnapshot built = marked(new PlotBounds(100, 200, 103, 203), 64, 67);
            MovedSnapshot shown = new MovedSnapshot(built, new PlotBounds(-9, -9, -6, -6), 0, 255);

            assertThat(shown.materialAt(-9, 0, -9)).contains(nameOf(0, 0, 0));
            assertThat(shown.materialAt(-6, 0, -6)).contains(nameOf(3, 0, 3));
        }

        @Test
        @DisplayName("is not mirrored, so the far corner is the far corner")
        void notMirrored() {
            BlockSnapshot built = marked(new PlotBounds(0, 0, 3, 3), 0, 3);
            MovedSnapshot shown = new MovedSnapshot(built, new PlotBounds(50, 70, 53, 73), 0, 255);

            assertThat(shown.materialAt(53, 0, 70))
                    .describedAs("high x and low z has to stay high x and low z")
                    .contains(nameOf(3, 0, 0));
        }
    }

    @Nested
    @DisplayName("the height")
    final class Height {

        @Test
        @DisplayName("starts at the floor of the plot it is shown on")
        void onTheFloor() {
            BlockSnapshot built = marked(new PlotBounds(0, 0, 3, 3), 64, 67);
            MovedSnapshot shown = new MovedSnapshot(built, new PlotBounds(0, 0, 3, 3), 0, 255);

            assertThat(shown.lowestY()).isZero();
            assertThat(shown.materialAt(0, 0, 0))
                    .describedAs("the block that was on the ground at 64 is the block on the ground at 0")
                    .contains(nameOf(0, 0, 0));
        }

        @Test
        @DisplayName("reaches as high as the build and no higher")
        void noTallerThanTheBuild() {
            BlockSnapshot built = marked(new PlotBounds(0, 0, 3, 3), 64, 67);
            MovedSnapshot shown = new MovedSnapshot(built, new PlotBounds(0, 0, 3, 3), 0, 255);

            // A build four blocks tall shown in a world two hundred and fifty six tall must not walk two
            // hundred and fifty six columns' worth of blocks to put down four.
            assertThat(shown.highestY()).isEqualTo(3);
        }

        @Test
        @DisplayName("is cut off at the top of the world rather than reaching past it")
        void cutAtTheTop() {
            BlockSnapshot built = marked(new PlotBounds(0, 0, 3, 3), 0, 99);
            MovedSnapshot shown = new MovedSnapshot(built, new PlotBounds(0, 0, 3, 3), 60, 79);

            assertThat(shown.highestY()).isEqualTo(79);
            assertThat(shown.materialAt(0, 80, 0)).isEmpty();
        }
    }

    @Nested
    @DisplayName("a plot of a different size")
    final class DifferentSize {

        @Test
        @DisplayName("bigger leaves the extra ground alone")
        void bigger() {
            BlockSnapshot built = marked(new PlotBounds(0, 0, 3, 3), 0, 3);
            MovedSnapshot shown = new MovedSnapshot(built, new PlotBounds(0, 0, 9, 9), 0, 255);

            assertThat(shown.materialAt(3, 0, 3)).contains(nameOf(3, 0, 3));
            assertThat(shown.materialAt(4, 0, 0))
                    .describedAs("outside the original's square, so the generator's ground stays")
                    .isEmpty();
        }

        @Test
        @DisplayName("smaller cuts the build off at its edge")
        void smaller() {
            BlockSnapshot built = marked(new PlotBounds(0, 0, 9, 9), 0, 3);
            MovedSnapshot shown = new MovedSnapshot(built, new PlotBounds(0, 0, 3, 3), 0, 255);

            assertThat(shown.materialAt(3, 0, 3)).contains(nameOf(3, 0, 3));
            assertThat(shown.materialAt(4, 0, 0))
                    .describedAs("off the viewing plot, so the plan has nothing to say about it")
                    .isEmpty();
        }
    }

    @Test
    @DisplayName("nothing is said about a block off the plot it is shown on")
    void offThePlot() {
        BlockSnapshot built = marked(new PlotBounds(0, 0, 3, 3), 0, 3);
        MovedSnapshot shown = new MovedSnapshot(built, new PlotBounds(10, 10, 13, 13), 0, 255);

        assertThat(shown.materialAt(9, 0, 10)).isEmpty();
        assertThat(shown.materialAt(10, -1, 10)).isEmpty();
    }

    @Test
    @DisplayName("a world whose top is below its floor is refused")
    void upsideDown() {
        BlockSnapshot built = marked(new PlotBounds(0, 0, 3, 3), 0, 3);

        assertThatThrownBy(() -> new MovedSnapshot(built, new PlotBounds(0, 0, 3, 3), 60, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
