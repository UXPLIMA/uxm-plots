package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Neighbours and distance, which the merge and the auto claim both read. */
final class PlotCoordinatesTest {

    private final PlotCoordinates origin = new PlotCoordinates(0, 0);

    @Test
    @DisplayName("the four neighbours are one step away in each direction")
    void theFourNeighbours() {
        assertThat(origin.north()).isEqualTo(new PlotCoordinates(0, -1));
        assertThat(origin.south()).isEqualTo(new PlotCoordinates(0, 1));
        assertThat(origin.west()).isEqualTo(new PlotCoordinates(-1, 0));
        assertThat(origin.east()).isEqualTo(new PlotCoordinates(1, 0));
    }

    @Test
    @DisplayName("a plot that shares an edge touches, and a corner does not")
    void onlyAnEdgeTouches() {
        assertThat(origin.touches(origin.north())).isTrue();
        assertThat(origin.touches(origin.east())).isTrue();
        assertThat(origin.touches(new PlotCoordinates(1, 1))).isFalse();
        assertThat(origin.touches(new PlotCoordinates(2, 0))).isFalse();
    }

    @Test
    @DisplayName("a plot does not touch itself, so a merge cannot name one plot twice")
    void aPlotDoesNotTouchItself() {
        assertThat(origin.touches(origin)).isFalse();
    }

    @Test
    @DisplayName("distance is counted along the grid, the way a player walks the roads")
    void distanceIsCountedAlongTheGrid() {
        assertThat(origin.distanceTo(new PlotCoordinates(3, 4))).isEqualTo(7);
        assertThat(origin.distanceTo(new PlotCoordinates(-3, -4))).isEqualTo(7);
        assertThat(origin.distanceTo(origin)).isZero();
    }

    @Test
    @DisplayName("written down it is the two axes, which is what an id carries")
    void writtenDownItIsTwoAxes() {
        assertThat(new PlotCoordinates(-3, 5)).hasToString("-3;5");
    }
}
