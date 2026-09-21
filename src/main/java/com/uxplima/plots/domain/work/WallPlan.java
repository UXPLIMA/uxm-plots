package com.uxplima.plots.domain.work;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

/**
 * Repaint the ring around a plot, and the block that sits on top of it.
 *
 * <p>Two heights and the outermost ring, which is a few hundred blocks on a plot of half a million. A claim
 * repaints this rather than the plot, which is what keeps taking a plot from being a chunk rewrite.
 *
 * @param bounds the plot
 * @param groundY the height the ring is built at
 * @param body the block the ring is made of, or empty to leave it
 * @param top the block on top of the ring, or empty to leave it
 */
@NullMarked
public record WallPlan(PlotBounds bounds, int groundY, Optional<String> body, Optional<String> top)
        implements BlockPlan {

    public WallPlan {
        Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(top, "top");
        if (body.isEmpty() && top.isEmpty()) {
            throw new IllegalArgumentException("a wall plan changes nothing at all");
        }
    }

    /** The plan a claim runs: the one block on top of the ring, and nothing else. */
    public static WallPlan justTheTop(PlotBounds bounds, int groundY, String top) {
        return new WallPlan(bounds, groundY, Optional.empty(), Optional.of(top));
    }

    @Override
    public int lowestY() {
        return groundY;
    }

    @Override
    public int highestY() {
        return groundY + 1;
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (!bounds.isEdge(blockX, blockZ)) {
            return Optional.empty();
        }
        if (y == groundY) {
            return body;
        }
        return y == groundY + 1 ? top : Optional.empty();
    }
}
