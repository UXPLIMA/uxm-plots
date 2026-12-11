package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import com.uxplima.plots.domain.world.PlotPrice;
import org.junit.jupiter.api.Test;

class PlotGridTest {

    // Plots of 10 blocks with roads of 3: plot 0 covers 0..9, the road 10..12, plot 1 starts at 13.
    private final PlotGrid grid = PlotGrid.of(10, 3);

    @Test
    void aBlockIsOnAPlotOrOnTheRoad() {
        assertThat(grid.plotAt(0, 0)).contains(new PlotCoordinates(0, 0));
        assertThat(grid.plotAt(9, 9)).contains(new PlotCoordinates(0, 0));
        assertThat(grid.plotAt(13, 0)).contains(new PlotCoordinates(1, 0));
        assertThat(grid.plotAt(-1, 0)).isEmpty();
        assertThat(grid.plotAt(-4, -4)).contains(new PlotCoordinates(-1, -1));
        assertThat(grid.isRoad(11, 5)).isTrue();
    }

    @Test
    void theNearestPlotFromARoadIsTheCloserSide() {
        assertThat(grid.nearestPlot(10, 5)).isEqualTo(new PlotCoordinates(0, 0));
        assertThat(grid.nearestPlot(12, 5)).isEqualTo(new PlotCoordinates(1, 0));
        assertThat(grid.nearestPlot(5, 5)).isEqualTo(new PlotCoordinates(0, 0));
    }

    @Test
    void boundsCentreAndEdgesFollowTheGrid() {
        PlotBounds second = grid.bounds(new PlotCoordinates(1, 0));

        assertThat(second).isEqualTo(new PlotBounds(13, 0, 22, 9));
        assertThat(second.area()).isEqualTo(100);
        assertThat(grid.centreBlock(new PlotCoordinates(1, 0))).isEqualTo(new PlotCoordinates(18, 5));
        assertThat(grid.isPlotEdge(13, 4)).isTrue();
        assertThat(grid.isPlotEdge(15, 4)).isFalse();
    }

    @Test
    void aWallBlockFacesTheNeighbourOnEachSideOfTheRingItIsOn() {
        PlotCoordinates plot = new PlotCoordinates(0, 0);
        assertThat(grid.acrossTheWall(0, 5)).containsExactly(plot.west());
        assertThat(grid.acrossTheWall(9, 5)).containsExactly(plot.east());
        assertThat(grid.acrossTheWall(5, 0)).containsExactly(plot.north());
        assertThat(grid.acrossTheWall(9, 9)).containsExactly(plot.east(), plot.south());
        assertThat(grid.acrossTheWall(5, 5)).isEmpty();
        assertThat(grid.acrossTheWall(11, 5)).isEmpty();
    }

    @Test
    void aRoadBlockListsThePlotsItSeparates() {
        assertThat(grid.between(11, 5)).containsExactly(new PlotCoordinates(0, 0), new PlotCoordinates(1, 0));
        assertThat(grid.between(11, 11))
                .containsExactly(
                        new PlotCoordinates(0, 0),
                        new PlotCoordinates(1, 0),
                        new PlotCoordinates(0, 1),
                        new PlotCoordinates(1, 1));
    }

    @Test
    void aMergeCoversThePlotsTheRoadsBetweenAndTheCrossing() {
        PlotCoordinates a = new PlotCoordinates(0, 0);
        PlotCoordinates b = new PlotCoordinates(1, 0);
        PlotCoordinates c = new PlotCoordinates(0, 1);
        PlotCoordinates d = new PlotCoordinates(1, 1);

        assertThat(grid.seamBetween(a, b)).isEqualTo(new PlotBounds(9, 0, 13, 9));
        assertThat(grid.piecesOf(List.of(a, b))).contains(new PlotBounds(10, 0, 12, 9));
        List<PlotBounds> square = grid.piecesOf(List.of(a, b, c, d));
        assertThat(square).hasSize(4 + 4 + 1).contains(new PlotBounds(10, 10, 12, 12));
        assertThat(PlotGrid.crossingsAmong(List.of(a, b, c))).isEmpty();
        assertThatThrownBy(() -> grid.seamBetween(a, d)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void piecesInsideTheWallsKeepTheOuterRingOutAndTheSeamIn() {
        PlotCoordinates a = new PlotCoordinates(0, 0);
        PlotCoordinates b = new PlotCoordinates(1, 0);

        assertThat(grid.piecesInsideTheWalls(List.of(a))).containsExactly(new PlotBounds(1, 1, 8, 8));
        assertThat(grid.piecesInsideTheWalls(List.of(a, b)))
                .containsExactlyInAnyOrder(
                        new PlotBounds(1, 1, 9, 8), new PlotBounds(13, 1, 21, 8), new PlotBounds(10, 1, 12, 8));
    }

    @Test
    void theRoadOfTwoPlotsIsWalledAtBothEnds() {
        List<PlotBounds> build = grid.piecesOf(List.of(new PlotCoordinates(0, 0), new PlotCoordinates(1, 0)));

        assertThat(PlotGrid.onTheOuterWall(build, 11, 0)).isTrue();
        assertThat(PlotGrid.onTheOuterWall(build, 11, 9)).isTrue();
        assertThat(PlotGrid.onTheOuterWall(build, 9, 0)).isTrue();
        assertThat(PlotGrid.onTheOuterWall(build, 11, 5)).isFalse();
        assertThat(PlotGrid.onTheOuterWall(build, 9, 5)).isFalse();
        assertThat(PlotGrid.onTheOuterWall(build, 11, -1)).isFalse();
    }

    @Test
    void anOpenCornerIsWalledRoundAndAClosedSquareIsNot() {
        PlotCoordinates a = new PlotCoordinates(0, 0);
        PlotCoordinates b = new PlotCoordinates(1, 0);
        PlotCoordinates c = new PlotCoordinates(0, 1);
        PlotCoordinates d = new PlotCoordinates(1, 1);
        List<PlotBounds> three = grid.piecesOf(List.of(a, b, c));
        List<PlotBounds> four = grid.piecesOf(List.of(a, b, c, d));

        assertThat(PlotGrid.onTheOuterWall(three, 11, 9)).isTrue();
        assertThat(PlotGrid.onTheOuterWall(three, 9, 11)).isTrue();
        assertThat(PlotGrid.onTheOuterWall(three, 9, 9)).isTrue();
        assertThat(PlotGrid.onTheOuterWall(four, 11, 9)).isFalse();
        assertThat(PlotGrid.onTheOuterWall(four, 9, 9)).isFalse();
        assertThat(PlotGrid.onTheOuterWall(four, 11, 0)).isTrue();
        assertThat(grid.piecesInsideTheWalls(List.of(a, b, c))).contains(new PlotBounds(10, 1, 12, 8));
        assertThat(grid.piecesInsideTheWalls(List.of(a, b, c, d))).contains(new PlotBounds(10, 1, 12, 9));
    }

    @Test
    void aGridWithoutRoadsHasNoCrossings() {
        PlotGrid tight = PlotGrid.of(8, 0);

        assertThat(tight.isRoad(8, 0)).isFalse();
        assertThat(tight.crossingAfter(new PlotCoordinates(0, 0))).isEmpty();
        assertThatThrownBy(() -> PlotGrid.of(0, 3)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anIdReadsBackFromItsText() {
        PlotId id = PlotId.of("plots", -3, 7);

        assertThat(id.toString()).isEqualTo("plots:-3;7");
        assertThat(PlotId.parse("plots:-3;7")).contains(id);
        assertThat(PlotId.parse("plots")).isEmpty();
        assertThat(PlotId.parse("plots:x;7")).isEmpty();
        assertThat(id.asFileName()).isEqualTo("plots_n3_7");
        assertThatThrownBy(() -> PlotId.of("a:b", 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aPriceClimbsWithEveryPlotHeld() {
        PlotPrice linear = new PlotPrice(
                new BigDecimal("100"), new BigDecimal("50"), PlotPrice.Curve.LINEAR, null, new BigDecimal("0.5"));
        PlotPrice geometric = new PlotPrice(
                new BigDecimal("100"), new BigDecimal("2"), PlotPrice.Curve.GEOMETRIC, null, BigDecimal.ZERO);

        assertThat(linear.forNumber(0)).isEqualByComparingTo("100");
        assertThat(linear.forNumber(2)).isEqualByComparingTo("200");
        assertThat(linear.refundFor(3)).isEqualByComparingTo("100");
        assertThat(geometric.forNumber(3)).isEqualByComparingTo("800");
        assertThat(PlotPrice.FREE.isFree()).isTrue();
    }

    @Test
    void aPriceThatFallsOrARefundAboveTheWholeIsRefused() {
        assertThatThrownBy(() -> new PlotPrice(
                        new BigDecimal("100"), new BigDecimal("0.5"), PlotPrice.Curve.GEOMETRIC, null, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PlotPrice(
                        new BigDecimal("100"), BigDecimal.ZERO, PlotPrice.Curve.FLAT, null, new BigDecimal("1.5")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PlotPrice.FREE.refundFor(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
