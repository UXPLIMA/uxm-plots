package com.uxplima.plots.domain;

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record BuildShape(List<PlotBounds> pieces) {

    public BuildShape {
        Objects.requireNonNull(pieces, "pieces");
        if (pieces.isEmpty()) {
            throw new IllegalArgumentException("a build covers some ground");
        }
        pieces = List.copyOf(pieces);
    }

    public static BuildShape of(PlotBounds square) {
        return new BuildShape(List.of(Objects.requireNonNull(square, "square")));
    }

    public boolean contains(int blockX, int blockZ) {
        for (PlotBounds piece : pieces) {
            if (piece.contains(blockX, blockZ)) {
                return true;
            }
        }
        return false;
    }

    public boolean isEdge(int blockX, int blockZ) {
        return contains(blockX, blockZ)
                && (!contains(blockX - 1, blockZ)
                        || !contains(blockX + 1, blockZ)
                        || !contains(blockX, blockZ - 1)
                        || !contains(blockX, blockZ + 1));
    }

    public int minX() {
        return pieces.stream().mapToInt(PlotBounds::minX).min().orElseThrow();
    }

    public int minZ() {
        return pieces.stream().mapToInt(PlotBounds::minZ).min().orElseThrow();
    }
}
