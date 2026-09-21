package com.uxplima.plots.domain.board;

import java.util.Objects;

import com.uxplima.plots.domain.PlotId;

/**
 * One line of a board.
 *
 * <p>The name and the value are already written out. A row that carried the plot and left the drawing to
 * whoever read it would be a row that has to look the owner up on every scoreboard tick, and a scoreboard
 * asks several times a second per player.
 *
 * @param place where it comes, counting from one
 * @param plot which build
 * @param name what to write: the plot's own name, or its owner's when it has none
 * @param value what it scored, already written the way a reader should see it
 */
public record BoardRow(int place, PlotId plot, String name, String value) {

    public BoardRow {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(value, "value");
        if (place < 1) {
            throw new IllegalArgumentException("a board row cannot be place " + place);
        }
    }
}
