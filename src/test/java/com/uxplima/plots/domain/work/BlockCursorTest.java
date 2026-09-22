package com.uxplima.plots.domain.work;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashSet;
import java.util.Set;

import com.uxplima.plots.domain.PlotBounds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The part of a block operation that is easy to get wrong.
 *
 * <p>A cursor that skips a block leaves a hole in a reset, and a cursor that repeats one wastes a fifth of
 * the work on a large plot. Neither is visible on a running server until somebody stands in the hole.
 */
final class BlockCursorTest {

    private final PlotBounds bounds = new PlotBounds(0, 0, 1, 1);

    @Test
    @DisplayName("it visits every block exactly once")
    void everyBlockExactlyOnce() {
        BlockCursor cursor = new BlockCursor(bounds, 10, 12);
        Set<String> seen = new LinkedHashSet<>();
        int steps = 0;

        while (!cursor.finished()) {
            assertThat(seen.add(cursor.x() + ":" + cursor.y() + ":" + cursor.z()))
                    .describedAs("visited twice at " + cursor.x() + ":" + cursor.y() + ":" + cursor.z())
                    .isTrue();
            cursor.step();
            steps++;
        }

        assertThat(steps).isEqualTo(2 * 2 * 3);
        assertThat(seen).hasSize(12);
    }

    @Test
    @DisplayName("it walks up a column before it moves along")
    void itwalksUpAColumnFirst() {
        BlockCursor cursor = new BlockCursor(bounds, 0, 2);

        assertThat(cursor.y()).isZero();
        cursor.step();
        assertThat(cursor.y()).isEqualTo(1);
        cursor.step();
        assertThat(cursor.y()).isEqualTo(2);
        cursor.step();
        assertThat(cursor.y()).isZero();
        assertThat(cursor.z()).isEqualTo(1);
    }

    @Test
    @DisplayName("it finishes a chunk before it starts the next one")
    void itfinishesAChunkFirst() {
        // Four chunks across and down, with the plot starting part way into the first one so the edge
        // chunks are cut. A plot that happened to start on a chunk line would prove the easy half.
        PlotBounds across = new PlotBounds(8, 8, 40, 40);
        BlockCursor cursor = new BlockCursor(across, 0, 1);
        Set<String> chunksDone = new LinkedHashSet<>();
        String inHand = "";

        while (!cursor.finished()) {
            String here = BlockWalk.chunkOf(cursor.x()) + ":" + BlockWalk.chunkOf(cursor.z());
            if (!here.equals(inHand)) {
                assertThat(chunksDone.add(here))
                        .describedAs("came back to chunk " + here + " after leaving it")
                        .isTrue();
                inHand = here;
            }
            cursor.step();
        }

        assertThat(chunksDone)
                .describedAs("the batch is handed to the region that owns the block the cursor stands on,"
                        + " so a walk that wandered between chunks would be writing blocks a different"
                        + " thread owns")
                .hasSize(9);
    }

    @Test
    @DisplayName("where the cursor stands is where the walk says it is")
    void thetallyIsTheWalkIndex() {
        PlotBounds across = new PlotBounds(-5, -5, 20, 20);
        BlockCursor cursor = new BlockCursor(across, -2, 3);

        while (!cursor.finished()) {
            assertThat(cursor.done())
                    .describedAs("at " + cursor.x() + ":" + cursor.y() + ":" + cursor.z())
                    .isEqualTo(BlockWalk.indexOf(across, -2, 3, cursor.x(), cursor.y(), cursor.z()));
            cursor.step();
        }

        assertThat(cursor.done())
                .describedAs("the cursor walks the order and a snapshot counts along it. Two copies of"
                        + " one order is every restored block coming back in the wrong place, which is a"
                        + " plot rebuilt inside out rather than an error")
                .isEqualTo(cursor.total());
    }

    @Test
    @DisplayName("the count of what is done agrees with how many steps were taken")
    void thecountAgreesWithTheSteps() {
        BlockCursor cursor = new BlockCursor(new PlotBounds(0, 0, 3, 3), -4, 4);
        long steps = 0;

        while (!cursor.finished()) {
            assertThat(cursor.done()).describedAs("after " + steps + " steps").isEqualTo(steps);
            cursor.step();
            steps++;
        }

        assertThat(cursor.done()).isEqualTo(cursor.total()).isEqualTo(steps);
    }

    @Test
    @DisplayName("stepping past the end changes nothing")
    void steppingPastTheEndIsSafe() {
        BlockCursor cursor = new BlockCursor(new PlotBounds(0, 0, 0, 0), 0, 0);
        cursor.step();
        assertThat(cursor.finished()).isTrue();

        cursor.step();
        cursor.step();

        assertThat(cursor.finished()).isTrue();
        assertThat(cursor.done()).isEqualTo(1L);
    }

    @Test
    @DisplayName("a plot on the negative side is walked the same way")
    void anegativePlotIsWalkedTheSame() {
        BlockCursor cursor = new BlockCursor(new PlotBounds(-4, -4, -3, -3), -1, 0);
        long steps = 0;
        while (!cursor.finished()) {
            cursor.step();
            steps++;
        }
        assertThat(steps).isEqualTo(2 * 2 * 2);
    }

    @Test
    @DisplayName("a height range the wrong way round is refused rather than walked backwards")
    void aninvertedRangeIsRefused() {
        assertThatThrownBy(() -> new BlockCursor(bounds, 10, 9)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("the total is the area times the height, counted as a long")
    void thetotalIsTheWholeColumn() {
        BlockCursor cursor = new BlockCursor(new PlotBounds(0, 0, 63, 63), -64, 319);

        assertThat(cursor.total()).isEqualTo(64L * 64L * 384L);
    }
}
