package com.uxplima.plots.domain.work;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.BuildShape;
import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

/**
 * Repaint the ring around a plot, and the course that sits on top of it.
 *
 * <p>Two heights and the outermost ring, which is a few hundred blocks on a plot of half a million. A claim
 * repaints this rather than the plot, which is what keeps taking a plot from being a chunk rewrite.
 *
 * <p><b>Each height is a list and not a block,</b> for the same reason a floor is: the two things anybody
 * asks for are a chequered ring and a mix, and neither is one material. A list of one is one material, so
 * the claim mark and a plain wall cost nothing for the generality. Which material lands where is decided by
 * the position, so the same ring laid twice looks the same both times.
 *
 * <p>An empty list means leave that height alone. That is what lets a claim repaint the top course without
 * saying anything about the wall under it.
 *
 * @param bounds the plot
 * @param groundY the height the ring is built at
 * @param body the materials the ring is made of, in the order they repeat, or empty to leave it
 * @param top the materials of the course on top of the ring, or empty to leave it
 * @param tile how many blocks long one run of the pattern is, at least one
 * @param shape the build the ring goes round, which for a single plot is its square: on a merged build the
 *     ring follows the edge of the whole build, so no wall goes up across the roads the merge opened
 */
@NullMarked
public record WallPlan(PlotBounds bounds, int groundY, List<String> body, List<String> top, int tile, BuildShape shape)
        implements BlockPlan {

    /** The ring round one plot. */
    public WallPlan(PlotBounds bounds, int groundY, List<String> body, List<String> top, int tile) {
        this(bounds, groundY, body, top, tile, BuildShape.of(bounds));
    }

    public WallPlan {
        Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(top, "top");
        if (body.isEmpty() && top.isEmpty()) {
            throw new IllegalArgumentException("a wall plan changes nothing at all");
        }
        if (tile < 1) {
            throw new IllegalArgumentException("a pattern run is at least one block long, got " + tile);
        }
        body = List.copyOf(body);
        top = List.copyOf(top);
    }

    /** The plan a claim runs: the one block on top of the ring, and nothing else. */
    public static WallPlan justTheTop(PlotBounds bounds, int groundY, String top) {
        return new WallPlan(bounds, groundY, List.of(), List.of(top), 1);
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
        // This piece's own ground, and the build's edge. The bounds keep the walk to the piece it was queued
        // for; the shape says where the build stops.
        if (!bounds.contains(blockX, blockZ) || !shape.isEdge(blockX, blockZ)) {
            return Optional.empty();
        }
        if (y == groundY) {
            return pick(body, blockX, blockZ);
        }
        return y == groundY + 1 ? pick(top, blockX, blockZ) : Optional.empty();
    }

    /**
     * Which material a position on the ring gets.
     *
     * <p>Counted from the plot's own corner rather than from the world origin, so the same pattern looks
     * the same on every plot instead of being cut differently depending on where the plot sits.
     */
    private Optional<String> pick(List<String> pattern, int blockX, int blockZ) {
        if (pattern.isEmpty()) {
            return Optional.empty();
        }
        int column = Math.floorDiv(blockX - shape.minX(), tile);
        int row = Math.floorDiv(blockZ - shape.minZ(), tile);
        return Optional.of(pattern.get(Math.floorMod(column + row, pattern.size())));
    }
}
