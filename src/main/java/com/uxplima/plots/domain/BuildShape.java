package com.uxplima.plots.domain;

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * The ground one build covers: a plot's square, or every piece of a merged build.
 *
 * <p>A floor, a wall and a border are laid over a build and not over the square somebody stands on. Laid by
 * square on a merge, a wall went up round that square, across the roads the merge had opened, and a floor
 * stopped at the line where the wall used to be. The edge of a build is where its ground stops: a block of
 * it with a block beside it that is not. On a single plot that is the ring round its square, as it always
 * was.
 *
 * @param pieces the rectangles the build covers, at least one
 */
@NullMarked
public record BuildShape(List<PlotBounds> pieces) {

    public BuildShape {
        Objects.requireNonNull(pieces, "pieces");
        if (pieces.isEmpty()) {
            throw new IllegalArgumentException("a build covers some ground");
        }
        pieces = List.copyOf(pieces);
    }

    /** The shape of one plot, which is its square. */
    public static BuildShape of(PlotBounds square) {
        return new BuildShape(List.of(Objects.requireNonNull(square, "square")));
    }

    /** Whether the block is on the build's ground. */
    public boolean contains(int blockX, int blockZ) {
        for (PlotBounds piece : pieces) {
            if (piece.contains(blockX, blockZ)) {
                return true;
            }
        }
        return false;
    }

    /** Whether the block is on the build's ground and beside a block that is not. */
    public boolean isEdge(int blockX, int blockZ) {
        return contains(blockX, blockZ)
                && (!contains(blockX - 1, blockZ)
                        || !contains(blockX + 1, blockZ)
                        || !contains(blockX, blockZ - 1)
                        || !contains(blockX, blockZ + 1));
    }

    /** The west edge of the whole build, which a pattern is counted from. */
    public int minX() {
        return pieces.stream().mapToInt(PlotBounds::minX).min().orElseThrow();
    }

    /** The north edge of the whole build, which a pattern is counted from. */
    public int minZ() {
        return pieces.stream().mapToInt(PlotBounds::minZ).min().orElseThrow();
    }
}
