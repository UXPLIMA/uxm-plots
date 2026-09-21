package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The grades are granted one by one rather than as a ladder. These hold that shape, because the day
 * somebody makes CONTAINER imply BUILD is the day a friend empties a shulker.
 */
final class TrustGradeTest {

    @Test
    @DisplayName("a grade is written in the one case an operator and a player both type")
    void theKeyIsLowerCase() {
        assertThat(TrustGrade.BUILD.key()).isEqualTo("build");
        assertThat(TrustGrade.CONTAINER.key()).isEqualTo("container");
    }

    @Test
    @DisplayName("a grade is read back whatever case it was typed in")
    void parsingIgnoresCase() {
        assertThat(TrustGrade.parse("build")).contains(TrustGrade.BUILD);
        assertThat(TrustGrade.parse("BUILD")).contains(TrustGrade.BUILD);
        assertThat(TrustGrade.parse("  settings ")).contains(TrustGrade.SETTINGS);
    }

    @Test
    @DisplayName("a word that is not a grade answers empty rather than throwing at a player")
    void anUnknownGradeAnswersEmpty() {
        assertThat(TrustGrade.parse("owner")).isEmpty();
        assertThat(TrustGrade.parse("")).isEmpty();
    }

    @Test
    @DisplayName("every grade is in the full set, so a new one cannot be forgotten")
    void theFullSetHoldsEveryGrade() {
        assertThat(TrustGrade.ALL).containsExactlyInAnyOrder(TrustGrade.values());
    }

    @Test
    @DisplayName("the default grant builds and interacts, and opens nothing")
    void theDefaultGrantOpensNothing() {
        assertThat(TrustGrade.DEFAULT).containsExactlyInAnyOrder(TrustGrade.BUILD, TrustGrade.INTERACT);
        assertThat(TrustGrade.DEFAULT).doesNotContain(TrustGrade.CONTAINER, TrustGrade.SETTINGS);
    }
}
