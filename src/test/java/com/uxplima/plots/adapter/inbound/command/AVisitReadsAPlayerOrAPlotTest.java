package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What {@code /plot visit} was asked for: a player and which of their plots, read off the end of the line.
 *
 * <p>Whatever is not a player is then a plot, by its id or its name, so the whole line is kept for that.
 */
final class AVisitReadsAPlayerOrAPlotTest {

    @Test
    @DisplayName("a number after a name is which of their plots, and anything else is the first")
    void aNumberAfterANameIsWhichPlot() {
        assertThat(PlotCommand.Visit.read("Steve 2")).isEqualTo(new PlotCommand.Visit("Steve", 2));
        assertThat(PlotCommand.Visit.read("  Steve  ")).isEqualTo(new PlotCommand.Visit("Steve", 1));
        assertThat(PlotCommand.Visit.read("creative:-3;5")).isEqualTo(new PlotCommand.Visit("creative:-3;5", 1));
        assertThat(PlotCommand.Visit.read("Sky Garden")).isEqualTo(new PlotCommand.Visit("Sky Garden", 1));
        assertThat(PlotCommand.Visit.read("Steve 0"))
                .describedAs("there is no plot number nought, so it is part of what was typed")
                .isEqualTo(new PlotCommand.Visit("Steve 0", 1));
        assertThat(PlotCommand.Visit.read("7")).isEqualTo(new PlotCommand.Visit("7", 1));
    }
}
