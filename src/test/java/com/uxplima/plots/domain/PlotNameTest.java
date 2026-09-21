package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot name is written by one player and read by every other one, in a window and on a hologram. The
 * cases below are the ways a player could make it say something the server never approved.
 */
final class PlotNameTest {

    @Test
    @DisplayName("an ordinary name is kept as it was typed, without the padding")
    void anOrdinaryNameIsKept() {
        assertThat(PlotName.of("  Sky Castle  ", 32).value()).isEqualTo("Sky Castle");
    }

    @Test
    @DisplayName("a name is searched in one case, so looking for castle finds Sky Castle")
    void theSearchKeyIsFolded() {
        assertThat(PlotName.of("Sky Castle", 32).searchKey()).isEqualTo("sky castle");
    }

    @Test
    @DisplayName("markup is refused, because a name is drawn in a window everybody opens")
    void markupIsRefused() {
        assertThatThrownBy(() -> PlotName.of("<red>Sky", 32)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PlotName.of("Sky>", 32)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a colour code is refused in both spellings")
    void aColourCodeIsRefused() {
        assertThatThrownBy(() -> PlotName.of("&cSky", 32)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PlotName.of("§cSky", 32)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a newline is refused, because it would break the line it sits in")
    void aControlCharacterIsRefused() {
        assertThatThrownBy(() -> PlotName.of("Sky\nCastle", 32)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a blank name is refused")
    void aBlankNameIsRefused() {
        assertThatThrownBy(() -> PlotName.of("   ", 32)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("the length is the operator's, and it is measured after the padding is taken off")
    void theLengthIsTheOperators() {
        assertThat(PlotName.of("abcd", 4).value()).isEqualTo("abcd");
        assertThat(PlotName.of("  abcd  ", 4).value()).isEqualTo("abcd");
        assertThatThrownBy(() -> PlotName.of("abcde", 4)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("two names with the same text are the same name")
    void equalityIsByText() {
        assertThat(PlotName.of("Sky", 32)).isEqualTo(PlotName.of("Sky", 32));
        assertThat(PlotName.of("Sky", 32)).isNotEqualTo(PlotName.of("sky", 32));
    }
}
