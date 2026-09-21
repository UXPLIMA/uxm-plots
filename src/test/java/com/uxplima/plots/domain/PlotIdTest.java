package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The id is what a snapshot, an archive entry and a contest record point at, so the two things that matter
 * are that it survives being written down and that it refuses anything ambiguous rather than guessing.
 */
final class PlotIdTest {

    @Test
    @DisplayName("an id written down reads back as itself")
    void itSurvivesBeingWrittenDown() {
        PlotId id = PlotId.of("creative", -3, 5);
        assertThat(id).hasToString("creative:-3;5");
        assertThat(PlotId.parse(id.toString())).contains(id);
    }

    @Test
    @DisplayName("a world name with a colon in it is refused rather than truncated")
    void aColonInAWorldNameIsRefused() {
        assertThatThrownBy(() -> PlotId.of("crea:tive", 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a world name with an underscore or a hyphen still reads back")
    void anAwkwardWorldNameStillReadsBack() {
        PlotId id = PlotId.of("plot-world_2", 12, -7);
        assertThat(PlotId.parse(id.toString())).contains(id);
    }

    @Test
    @DisplayName("text that is not an id answers empty instead of throwing")
    void nonsenseAnswersEmpty() {
        assertThat(PlotId.parse("")).isEmpty();
        assertThat(PlotId.parse("creative")).isEmpty();
        assertThat(PlotId.parse("creative:")).isEmpty();
        assertThat(PlotId.parse("creative:3")).isEmpty();
        assertThat(PlotId.parse("creative:3;")).isEmpty();
        assertThat(PlotId.parse("creative:;3")).isEmpty();
        assertThat(PlotId.parse("creative:a;b")).isEmpty();
        assertThat(PlotId.parse(":3;4")).isEmpty();
    }

    @Test
    @DisplayName("a file name carries the id and holds nothing a file system reads")
    void theFileNameIsSafe() {
        assertThat(PlotId.of("creative", -3, 5).asFileName()).isEqualTo("creative_n3_5");
        assertThat(PlotId.of("creative", 0, 0).asFileName()).isEqualTo("creative_0_0");
    }

    @Test
    @DisplayName("two plots one apart never share a file name")
    void fileNamesDoNotCollide() {
        assertThat(PlotId.of("w", -3, 5).asFileName())
                .isNotEqualTo(PlotId.of("w", 3, 5).asFileName());
        assertThat(PlotId.of("w", 3, 5).asFileName())
                .isNotEqualTo(PlotId.of("w", 5, 3).asFileName());
    }

    @Test
    @DisplayName("the id is the world and the position, so two worlds never collide")
    void twoWorldsNeverCollide() {
        assertThat(PlotId.of("one", 0, 0)).isNotEqualTo(PlotId.of("two", 0, 0));
    }

    @Test
    @DisplayName("a blank world is not a world")
    void aBlankWorldIsRefused() {
        assertThatThrownBy(() -> PlotId.of("  ", 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
