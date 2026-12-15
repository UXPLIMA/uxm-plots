package com.uxplima.plots.domain.board;

import java.util.Objects;

import com.uxplima.plots.domain.PlotId;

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
