package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** What a plot covers, and the ring the cross boundary protections ask about. */
final class PlotBoundsTest {

    private final PlotBounds bounds = new PlotBounds(0, 0, 7, 7);

    @Test
    @DisplayName("both corners are inside, so the width counts them both")
    void bothCornersAreInside() {
        assertThat(bounds.width()).isEqualTo(8);
        assertThat(bounds.depth()).isEqualTo(8);
        assertThat(bounds.area()).isEqualTo(64L);
        assertThat(bounds.contains(0, 0)).isTrue();
        assertThat(bounds.contains(7, 7)).isTrue();
        assertThat(bounds.contains(8, 7)).isFalse();
    }

    @Test
    @DisplayName("a plot large enough to overflow an int still counts its area")
    void alargePlotStillCountsItsArea() {
        PlotBounds huge = new PlotBounds(0, 0, 99_999, 99_999);
        assertThat(huge.area()).isEqualTo(10_000_000_000L);
    }

    @Test
    @DisplayName("the edge is the outermost ring and nothing inside it")
    void theEdgeIsTheOutermostRing() {
        assertThat(bounds.isEdge(0, 3)).isTrue();
        assertThat(bounds.isEdge(3, 7)).isTrue();
        assertThat(bounds.isEdge(1, 1)).isFalse();
        assertThat(bounds.isEdge(8, 8)).isFalse();
    }

    @Test
    @DisplayName("grown bounds reach the block just outside the wall, which is what a piston needs")
    void grownBoundsReachTheNeighbour() {
        PlotBounds grown = bounds.grownBy(1);
        assertThat(grown).isEqualTo(new PlotBounds(-1, -1, 8, 8));
        assertThat(grown.contains(8, 8)).isTrue();
        assertThat(bounds.contains(8, 8)).isFalse();
    }

    @Test
    @DisplayName("bounds cannot be grown by a negative number, which would quietly shrink them")
    void growingBackwardsIsRefused() {
        assertThatThrownBy(() -> bounds.grownBy(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a union covers both and everything between them")
    void aUnionCoversTheGap() {
        PlotBounds other = new PlotBounds(10, 10, 17, 17);
        assertThat(bounds.union(other)).isEqualTo(new PlotBounds(0, 0, 17, 17));
    }

    @Test
    @DisplayName("bounds whose corners are the wrong way round are refused")
    void invertedBoundsAreRefused() {
        assertThatThrownBy(() -> new PlotBounds(7, 0, 0, 7)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PlotBounds(0, 7, 7, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
