package com.uxplima.plots.domain.work;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.BuildShape;
import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

/**
 * Repaint the ground of a plot without touching what is standing on it.
 *
 * <p>One layer and the inside of the ring, so an owner who changes their floor keeps their build. Every
 * product in this market offers this and most of them do it by resetting the plot and putting the build
 * back, which is why theirs takes a minute and loses entities.
 *
 * <p>The pattern is a list rather than one material, because a checkerboard and a mixed field are the two
 * things anybody actually wants and neither is expressible with one block. Which material lands where is
 * decided by the position, so the same plot repainted twice looks the same both times.
 *
 * @param bounds the plot, so the outermost ring can be left to the wall
 * @param y the height of the ground
 * @param pattern the materials, in the order they repeat
 * @param tile how many blocks wide one square of the pattern is, at least one
 */
@NullMarked
public record FloorPlan(PlotBounds bounds, int y, List<String> pattern, int tile, BuildShape shape)
        implements BlockPlan {

    /** The floor of one plot. */
    public FloorPlan(PlotBounds bounds, int y, List<String> pattern, int tile) {
        this(bounds, y, pattern, tile, BuildShape.of(bounds));
    }

    public FloorPlan {
        Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(pattern, "pattern");
        if (pattern.isEmpty()) {
            throw new IllegalArgumentException("a floor pattern names no material");
        }
        if (tile < 1) {
            throw new IllegalArgumentException("a pattern square is at least one block wide, got " + tile);
        }
        pattern = List.copyOf(pattern);
    }

    @Override
    public int lowestY() {
        return y;
    }

    @Override
    public int highestY() {
        return y;
    }

    @Override
    public Optional<String> materialAt(int blockX, int blockY, int blockZ) {
        // Inside the build's edge rather than the square's, so a merged build's floor runs across the roads
        // the merge opened; and on this piece only, which is what the walk was queued for.
        if (blockY != y || !bounds.contains(blockX, blockZ) || shape.isEdge(blockX, blockZ)) {
            return Optional.empty();
        }
        return Optional.of(pattern.get(indexAt(blockX, blockZ)));
    }

    /**
     * Which material a square gets.
     *
     * <p>Counted from the plot's own corner rather than from the world origin, so the same pattern looks
     * the same on every plot instead of being cut differently depending on where the plot sits.
     */
    private int indexAt(int blockX, int blockZ) {
        int column = Math.floorDiv(blockX - shape.minX(), tile);
        int row = Math.floorDiv(blockZ - shape.minZ(), tile);
        return Math.floorMod(column + row, pattern.size());
    }
}
