package com.uxplima.plots.domain.level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * How far a plot has climbed, and what climbing costs.
 *
 * <p>The cases that matter are the two ends. A plot nobody has looked at is at level one rather than at
 * level zero, because a plot that exists is on the ladder and a level nobody wrote a word for is a level
 * that draws as nothing. And a plot at the top stays at the top: a bar that emptied once a plot had
 * finished climbing would read as a plot that had lost something.
 */
final class PlotLevelTest {

    private final LevelCurve curve = new LevelCurve(100L, 2.0d, 4);

    @Nested
    @DisplayName("the curve")
    final class Curve {

        @Test
        @DisplayName("charges more for each level than the one below it")
        void climbs() {
            assertThat(curve.costOf(1)).isEqualTo(100L);
            assertThat(curve.costOf(2)).isEqualTo(200L);
            assertThat(curve.costOf(3)).isEqualTo(400L);
        }

        @Test
        @DisplayName("counts every level below when it says what reaching one costs")
        void addsUpTheLevelsBelow() {
            assertThat(curve.totalFor(1)).isZero();
            assertThat(curve.totalFor(2)).isEqualTo(100L);
            assertThat(curve.totalFor(3)).isEqualTo(300L);
            assertThat(curve.totalFor(4)).isEqualTo(700L);
        }

        @Test
        @DisplayName("is evenly spaced when the operator asks for no growth at all")
        void staysFlatAtOne() {
            LevelCurve flat = new LevelCurve(50L, 1.0d, 5);

            assertThat(flat.costOf(1)).isEqualTo(50L);
            assertThat(flat.costOf(5)).isEqualTo(50L);
            assertThat(flat.totalFor(5)).isEqualTo(200L);
        }

        @Test
        @DisplayName("refuses a ladder that gets cheaper as it goes up")
        void refusesAShrinkingCurve() {
            assertThatThrownBy(() -> new LevelCurve(100L, 0.5d, 5)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("a plot")
    final class Plots {

        @Test
        @DisplayName("is at level one before anybody has said anything about it")
        void startsAtOne() {
            PlotLevel fresh = PlotLevel.of(0L, curve);

            assertThat(fresh.level()).isEqualTo(1);
            assertThat(fresh.points()).isZero();
            assertThat(fresh.isHighest()).isFalse();
        }

        @Test
        @DisplayName("climbs as it earns, one level at each total the curve names")
        void climbs() {
            assertThat(PlotLevel.of(99L, curve).level()).isEqualTo(1);
            assertThat(PlotLevel.of(100L, curve).level()).isEqualTo(2);
            assertThat(PlotLevel.of(299L, curve).level()).isEqualTo(2);
            assertThat(PlotLevel.of(300L, curve).level()).isEqualTo(3);
        }

        @Test
        @DisplayName("stops at the top and stays there, with a full bar rather than an empty one")
        void stopsAtTheTop() {
            PlotLevel top = PlotLevel.of(1_000_000L, curve);

            assertThat(top.level()).isEqualTo(4);
            assertThat(top.isHighest()).isTrue();
            assertThat(top.toGo()).isEmpty();
            assertThat(top.nextAt()).isEmpty();
            assertThat(top.progress()).isEqualTo(1.0d);
        }

        @Test
        @DisplayName("says how far through its level it is, which is what a bar draws")
        void saysHowFarThrough() {
            // Level two runs from 100 to 300, so 200 is halfway.
            assertThat(PlotLevel.of(200L, curve).progress()).isEqualTo(0.5d);
            assertThat(PlotLevel.of(100L, curve).progress()).isZero();
        }
    }

    @Nested
    @DisplayName("what earns a point")
    final class Weights {

        @Test
        @DisplayName("counts votes, visits and tips by the operator's own numbers")
        void countsTheThreeEverydayThings() {
            LevelWeights weights = new LevelWeights(java.util.Map.of(
                    LevelWeights.VOTE, 10L,
                    LevelWeights.VISIT, 1L,
                    LevelWeights.TIP, 2L,
                    LevelWeights.CONTEST_PLACE, 0L));

            assertThat(weights.pointsFor(3, 40, 5L, List.of())).isEqualTo(30L + 40L + 10L);
        }

        @Test
        @DisplayName("pays a contest place by how good it was, so turning up is not worth winning")
        void weighsAPlaceByHowGoodItWas() {
            LevelWeights weights = new LevelWeights(java.util.Map.of(LevelWeights.CONTEST_PLACE, 300L));

            assertThat(weights.pointsFor(0, 0, 0L, List.of(1))).isEqualTo(300L);
            assertThat(weights.pointsFor(0, 0, 0L, List.of(2))).isEqualTo(150L);
            assertThat(weights.pointsFor(0, 0, 0L, List.of(3))).isEqualTo(100L);
            // Every place counts, or the second contest would be worthless to enter.
            assertThat(weights.pointsFor(0, 0, 0L, List.of(1, 3))).isEqualTo(400L);
        }

        @Test
        @DisplayName("counts nothing for a weight the operator turned off")
        void obeysAZero() {
            LevelWeights weights = new LevelWeights(java.util.Map.of(LevelWeights.VISIT, 0L));

            assertThat(weights.pointsFor(0, 1000, 0L, List.of())).isZero();
        }

        @Test
        @DisplayName("refuses a weight that would take points away")
        void refusesANegativeWeight() {
            assertThatThrownBy(() -> new LevelWeights(java.util.Map.of(LevelWeights.VOTE, -1L)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
