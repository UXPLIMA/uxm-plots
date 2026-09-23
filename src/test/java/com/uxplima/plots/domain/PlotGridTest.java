package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * The arithmetic every other rule stands on.
 *
 * <p>These read like arithmetic because they are. The layout is one plot then one road, repeated, and the
 * cases worth writing down are the ones where that repetition is easy to get wrong: the far edge of a plot,
 * the first block of a road, and everything on the negative side of zero, where an integer division that
 * truncates towards zero rather than towards minus infinity gives two plots the same coordinates.
 */
final class PlotGridTest {

    /** A plot of eight with a road of two, small enough to count by hand. */
    private final PlotGrid grid = PlotGrid.of(8, 2);

    @Nested
    @DisplayName("which plot covers a block")
    final class PlotAt {

        @Test
        @DisplayName("the origin is the first block of plot zero")
        void theOriginIsPlotZero() {
            assertThat(grid.plotAt(0, 0)).contains(new PlotCoordinates(0, 0));
        }

        @Test
        @DisplayName("the last block of a plot still belongs to it")
        void theFarEdgeIsInside() {
            assertThat(grid.plotAt(7, 7)).contains(new PlotCoordinates(0, 0));
        }

        @Test
        @DisplayName("the block after a plot is road, and belongs to nobody")
        void theRoadBelongsToNobody() {
            assertThat(grid.plotAt(8, 0)).isEmpty();
            assertThat(grid.plotAt(9, 0)).isEmpty();
        }

        @Test
        @DisplayName("the block after the road opens the next plot")
        void theNextPlotStartsAfterTheRoad() {
            assertThat(grid.plotAt(10, 0)).contains(new PlotCoordinates(1, 0));
        }

        @Test
        @DisplayName("one axis on a road is enough to make the whole block a road")
        void oneAxisOnTheRoadIsEnough() {
            assertThat(grid.plotAt(4, 8)).isEmpty();
            assertThat(grid.plotAt(8, 4)).isEmpty();
        }

        @Test
        @DisplayName("the negative side repeats the same pattern")
        void theNegativeSideRepeats() {
            // The road on the negative side of plot zero is the two blocks before the origin.
            assertThat(grid.plotAt(-1, -1)).isEmpty();
            assertThat(grid.plotAt(-2, -2)).isEmpty();
            // And the plot before that runs from -10 to -3.
            assertThat(grid.plotAt(-3, -3)).contains(new PlotCoordinates(-1, -1));
            assertThat(grid.plotAt(-10, -10)).contains(new PlotCoordinates(-1, -1));
            assertThat(grid.plotAt(-11, -11)).isEmpty();
        }

        @Test
        @DisplayName("a grid with no road puts two plots against each other")
        void aGridWithNoRoadHasNoGap() {
            PlotGrid dense = PlotGrid.of(4, 0);
            assertThat(dense.plotAt(3, 0)).contains(new PlotCoordinates(0, 0));
            assertThat(dense.plotAt(4, 0)).contains(new PlotCoordinates(1, 0));
            assertThat(dense.isRoad(4, 0)).isFalse();
        }

        @Test
        @DisplayName("a shifted origin moves the whole grid and nothing else")
        void aShiftedOriginMovesEverything() {
            PlotGrid shifted = new PlotGrid(8, 2, 5, 5);
            assertThat(shifted.plotAt(5, 5)).contains(new PlotCoordinates(0, 0));
            assertThat(shifted.plotAt(4, 5)).isEmpty();
            assertThat(shifted.plotAt(12, 12)).contains(new PlotCoordinates(0, 0));
            assertThat(shifted.plotAt(13, 13)).isEmpty();
        }
    }

    @Nested
    @DisplayName("where a plot's corners are")
    final class Bounds {

        @Test
        @DisplayName("plot zero starts at the origin and is one plot wide")
        void plotZeroSitsOnTheOrigin() {
            assertThat(grid.bounds(new PlotCoordinates(0, 0))).isEqualTo(new PlotBounds(0, 0, 7, 7));
        }

        @Test
        @DisplayName("the next plot starts a whole cell later")
        void theNextPlotIsACellAway() {
            assertThat(grid.bounds(new PlotCoordinates(1, 0))).isEqualTo(new PlotBounds(10, 0, 17, 7));
        }

        @Test
        @DisplayName("a negative plot lands where the negative blocks are")
        void aNegativePlotIsWhereItsBlocksAre() {
            assertThat(grid.bounds(new PlotCoordinates(-1, -1))).isEqualTo(new PlotBounds(-10, -10, -3, -3));
        }

        @Test
        @DisplayName("every block a plot covers reads back as that plot")
        void boundsAndLookupAgree() {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    PlotCoordinates plot = new PlotCoordinates(x, z);
                    PlotBounds bounds = grid.bounds(plot);
                    assertThat(grid.plotAt(bounds.minX(), bounds.minZ())).contains(plot);
                    assertThat(grid.plotAt(bounds.maxX(), bounds.maxZ())).contains(plot);
                }
            }
        }

        @Test
        @DisplayName("a run of plots covers the roads between them")
        void aRunCoversItsRoads() {
            PlotBounds merged = grid.bounds(new PlotCoordinates(0, 0), new PlotCoordinates(1, 1));
            assertThat(merged).isEqualTo(new PlotBounds(0, 0, 17, 17));
            assertThat(merged.contains(8, 8)).isTrue();
        }
    }

    @Nested
    @DisplayName("the nearest plot to a block")
    final class Nearest {

        @Test
        @DisplayName("a block inside a plot is nearest to that plot")
        void insideAnswersItself() {
            assertThat(grid.nearestPlot(4, 4)).isEqualTo(new PlotCoordinates(0, 0));
        }

        @Test
        @DisplayName("the near half of a road rounds back")
        void theNearHalfRoundsBack() {
            assertThat(grid.nearestPlot(8, 4)).isEqualTo(new PlotCoordinates(0, 0));
        }

        @Test
        @DisplayName("the far half of a road rounds forward")
        void theFarHalfRoundsForward() {
            assertThat(grid.nearestPlot(9, 4)).isEqualTo(new PlotCoordinates(1, 0));
        }

        @Test
        @DisplayName("a wide road still answers on both sides")
        void aWideRoadStillAnswers() {
            PlotGrid wide = PlotGrid.of(8, 5);
            assertThat(wide.nearestPlot(8, 0)).isEqualTo(new PlotCoordinates(0, 0));
            assertThat(wide.nearestPlot(12, 0)).isEqualTo(new PlotCoordinates(1, 0));
        }
    }

    @Nested
    @DisplayName("the middle and the edge")
    final class MiddleAndEdge {

        @Test
        @DisplayName("the middle of a plot is inside it")
        void theMiddleIsInside() {
            PlotCoordinates plot = new PlotCoordinates(3, -2);
            PlotCoordinates middle = grid.centreBlock(plot);
            assertThat(grid.plotAt(middle.x(), middle.z())).contains(plot);
        }

        @Test
        @DisplayName("the outermost ring of a plot is its edge, and the road is not")
        void theEdgeIsTheOutermostRing() {
            assertThat(grid.isPlotEdge(0, 0)).isTrue();
            assertThat(grid.isPlotEdge(7, 3)).isTrue();
            assertThat(grid.isPlotEdge(3, 3)).isFalse();
            assertThat(grid.isPlotEdge(8, 3)).isFalse();
        }
    }

    @Nested
    @DisplayName("what a grid refuses")
    final class Refusals {

        @Test
        @DisplayName("a plot narrower than one block is not a plot")
        void aPlotNeedsAWidth() {
            assertThatThrownBy(() -> PlotGrid.of(0, 2)).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("a road cannot be narrower than nothing")
        void aRoadCannotBeNegative() {
            assertThatThrownBy(() -> PlotGrid.of(8, -1)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    @DisplayName("a road answers empty and says so through isRoad as well")
    void isRoadAgreesWithPlotAt() {
        Optional<PlotCoordinates> none = grid.plotAt(8, 8);
        assertThat(none).isEmpty();
        assertThat(grid.isRoad(8, 8)).isTrue();
        assertThat(grid.isRoad(0, 0)).isFalse();
    }

    @Nested
    @DisplayName("which plots a block lies between")
    final class Between {

        @Test
        @DisplayName("a block inside a plot lies in that plot alone")
        void insideIsOne() {
            assertThat(grid.between(3, 3)).containsExactly(new PlotCoordinates(0, 0));
        }

        @Test
        @DisplayName("a block on the road lies between the plot before it and the plot after it")
        void aRoadIsTwo() {
            assertThat(grid.between(8, 3)).containsExactly(new PlotCoordinates(0, 0), new PlotCoordinates(1, 0));
            assertThat(grid.between(3, 9)).containsExactly(new PlotCoordinates(0, 0), new PlotCoordinates(0, 1));
        }

        @Test
        @DisplayName("a crossing lies between four, and the negative side repeats")
        void aCrossingIsFour() {
            assertThat(grid.between(8, 8))
                    .containsExactly(
                            new PlotCoordinates(0, 0),
                            new PlotCoordinates(1, 0),
                            new PlotCoordinates(0, 1),
                            new PlotCoordinates(1, 1));
            assertThat(grid.between(-1, 3)).containsExactly(new PlotCoordinates(-1, 0), new PlotCoordinates(0, 0));
        }
    }

    @Nested
    @DisplayName("the strip between two plots, which a merge opens")
    final class SeamBetween {

        @Test
        @DisplayName("side by side along x: the west plot's wall, the road and the east plot's wall")
        void alongX() {
            assertThat(grid.seamBetween(new PlotCoordinates(0, 0), new PlotCoordinates(1, 0)))
                    .isEqualTo(new PlotBounds(7, 0, 10, 7));
        }

        @Test
        @DisplayName("side by side along z, in either order, and on the negative side")
        void alongZ() {
            assertThat(grid.seamBetween(new PlotCoordinates(0, 1), new PlotCoordinates(0, 0)))
                    .isEqualTo(new PlotBounds(0, 7, 7, 10));
            assertThat(grid.seamBetween(new PlotCoordinates(-1, 0), new PlotCoordinates(0, 0)))
                    .isEqualTo(new PlotBounds(-3, 0, 0, 7));
        }

        @Test
        @DisplayName("none of either build is in it, past the wall facing the road")
        void noneOfEitherBuild() {
            PlotBounds seam = grid.seamBetween(new PlotCoordinates(0, 0), new PlotCoordinates(1, 0));

            assertThat(seam.contains(6, 3)).describedAs("inside the west plot").isFalse();
            assertThat(seam.contains(11, 3)).describedAs("inside the east plot").isFalse();
            assertThat(seam.contains(8, 3)).describedAs("the road").isTrue();
        }

        @Test
        @DisplayName("two plots that are not next door have no seam")
        void farApartIsRefused() {
            assertThatThrownBy(() -> grid.seamBetween(new PlotCoordinates(0, 0), new PlotCoordinates(1, 1)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("the crossing where four plots meet")
    final class Crossing {

        @Test
        @DisplayName("is the square of road to the south east of a plot")
        void isTheRoadSquare() {
            assertThat(grid.crossingAfter(new PlotCoordinates(0, 0))).contains(new PlotBounds(8, 8, 9, 9));
            assertThat(PlotGrid.of(8, 0).crossingAfter(new PlotCoordinates(0, 0)))
                    .describedAs("plots with no road between them meet at a point")
                    .isEmpty();
        }

        @Test
        @DisplayName("is inside a build only when all four plots round it are")
        void onlyWhenClosedIn() {
            PlotCoordinates a = new PlotCoordinates(0, 0);
            PlotCoordinates b = new PlotCoordinates(1, 0);
            PlotCoordinates c = new PlotCoordinates(0, 1);
            PlotCoordinates d = new PlotCoordinates(1, 1);

            assertThat(PlotGrid.crossingsAmong(java.util.List.of(a, b, c, d))).containsExactly(a);
            assertThat(PlotGrid.crossingsAmong(java.util.List.of(a, b, c)))
                    .describedAs("an L of three has a corner of road that is still somebody's way through")
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("the walls two plots face each other with")
    final class WallsFacing {

        @Test
        @DisplayName("are the two lines of the seam inside the plots, and not the road between them")
        void twoLinesNotTheRoad() {
            assertThat(grid.wallsFacing(new PlotCoordinates(0, 0), new PlotCoordinates(1, 0)))
                    .containsExactly(new PlotBounds(7, 0, 7, 7), new PlotBounds(10, 0, 10, 7));
            assertThat(grid.wallsFacing(new PlotCoordinates(0, 1), new PlotCoordinates(0, 0)))
                    .containsExactly(new PlotBounds(0, 7, 7, 7), new PlotBounds(0, 10, 7, 10));
        }
    }

    @Nested
    @DisplayName("the pieces a merged build is made of")
    final class Pieces {

        @Test
        @DisplayName("two plots side by side are two squares and the road between their walls")
        void twoAndARoad() {
            assertThat(grid.piecesOf(java.util.List.of(new PlotCoordinates(1, 0), new PlotCoordinates(0, 0))))
                    .containsExactly(
                            new PlotBounds(0, 0, 7, 7), new PlotBounds(10, 0, 17, 7), new PlotBounds(8, 0, 9, 7));
        }

        @Test
        @DisplayName("a square of four is four plots, four roads and the crossing, and a plot alone is itself")
        void aSquareOfFour() {
            java.util.List<PlotBounds> pieces = grid.piecesOf(java.util.List.of(
                    new PlotCoordinates(0, 0),
                    new PlotCoordinates(1, 0),
                    new PlotCoordinates(0, 1),
                    new PlotCoordinates(1, 1)));

            assertThat(pieces).hasSize(9).contains(new PlotBounds(8, 8, 9, 9));
            assertThat(grid.piecesOf(java.util.List.of(new PlotCoordinates(2, 2))))
                    .containsExactly(grid.bounds(new PlotCoordinates(2, 2)));
        }
    }
}
