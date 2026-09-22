package com.uxplima.plots.domain.work;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The walk that decides which chunk a world generates next.
 *
 * <p>Two things have to be true of it and neither is obvious by reading it. Every step lands on a chunk no
 * other step lands on, so a world is never generated twice and is never left with a hole; and the steps
 * come out from the middle, so a run that is stopped halfway leaves a finished middle rather than a
 * finished corner.
 */
final class PregenerationTest {

    @Test
    @DisplayName("a radius of nothing is the one chunk in the middle")
    void aradiusOfNothing() {
        Pregeneration walk = new Pregeneration(0, 0, 0);

        assertThat(walk.total()).isEqualTo(1L);
        assertThat(walk.at(0L)).isEqualTo(new Pregeneration.ChunkAt(0, 0));
        assertThat(walk.finished(1L)).isTrue();
    }

    @Test
    @DisplayName("the square holds every chunk exactly once, however big it is")
    void everyChunkExactlyOnce() {
        for (int radius : List.of(1, 2, 3, 7, 12)) {
            Pregeneration walk = new Pregeneration(0, 0, radius);
            Set<Pregeneration.ChunkAt> seen = new LinkedHashSet<>();

            for (long step = 0L; step < walk.total(); step++) {
                Pregeneration.ChunkAt at = walk.at(step);
                assertThat(Math.max(Math.abs(at.x()), Math.abs(at.z())))
                        .describedAs("step %d of a radius of %d landed outside the square", step, radius)
                        .isLessThanOrEqualTo(radius);
                seen.add(at);
            }

            assertThat(seen)
                    .describedAs("a step that lands twice is a chunk generated twice, and a chunk nothing"
                            + " lands on is a hole in the world nobody finds until somebody walks into it")
                    .hasSize((int) walk.total());
        }
    }

    @Test
    @DisplayName("it goes outwards, so a run that is stopped halfway leaves a finished middle")
    void itgoesOutwards() {
        Pregeneration walk = new Pregeneration(0, 0, 4);
        List<Integer> rings = new ArrayList<>();

        for (long step = 0L; step < walk.total(); step++) {
            Pregeneration.ChunkAt at = walk.at(step);
            rings.add(Math.max(Math.abs(at.x()), Math.abs(at.z())));
        }

        assertThat(rings)
                .describedAs("players start in the middle, so the middle is the part that has to be there"
                        + " when the run is still going")
                .isSorted();
    }

    @Test
    @DisplayName("the centre moves the whole square with it")
    void thecentreMovesIt() {
        Pregeneration walk = new Pregeneration(100, -40, 1);

        assertThat(walk.at(0L)).isEqualTo(new Pregeneration.ChunkAt(100, -40));
        for (long step = 0L; step < walk.total(); step++) {
            Pregeneration.ChunkAt at = walk.at(step);
            assertThat(Math.abs(at.x() - 100)).isLessThanOrEqualTo(1);
            assertThat(Math.abs(at.z() + 40)).isLessThanOrEqualTo(1);
        }
    }

    @Test
    @DisplayName("a widened radius keeps every step it had, so nothing is generated twice after a change")
    void awiderSquareKeepsTheOrder() {
        Pregeneration narrow = new Pregeneration(0, 0, 3);
        Pregeneration wide = new Pregeneration(0, 0, 9);

        for (long step = 0L; step < narrow.total(); step++) {
            assertThat(wide.at(step))
                    .describedAs("the mark is one number, so an operator who widens the square must not"
                            + " send the walk back over ground it has already done")
                    .isEqualTo(narrow.at(step));
        }
    }

    @Test
    @DisplayName("a step outside the square is a caller that did not ask whether it had finished")
    void astepOutsideIsRefused() {
        Pregeneration walk = new Pregeneration(0, 0, 1);

        assertThatThrownBy(() -> walk.at(walk.total())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> walk.at(-1L)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a square that reaches backwards is not a square")
    void anegativeRadiusIsRefused() {
        assertThatThrownBy(() -> new Pregeneration(0, 0, -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
