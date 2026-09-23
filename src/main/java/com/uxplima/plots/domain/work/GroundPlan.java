package com.uxplima.plots.domain.work;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.BuildShape;
import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

/**
 * Repaint what a plot is made of under the floor.
 *
 * <p>This is the fill, not the surface. The floor is the one course somebody stands on and this is
 * everything beneath it, which is what shows the moment anybody digs. An owner who laid a sandstone floor
 * over dirt has a sandstone plot until the first hole.
 *
 * <p><b>The bottom course of the world is never touched.</b> It is the floor of the world rather than of
 * the plot, and a diggable one is a hole into nothing. That is worth one line here and it is the kind of
 * thing nobody notices is missing until somebody falls out of the world.
 *
 * <p><b>This is the one face that can bury a build.</b> The other three write a single course each, and
 * each of those courses is part of the shell the generator laid. This one reaches into the ground a plot
 * has been hollowed out of, so a basement or a mine goes with it. That is why it photographs first and the
 * others do not.
 *
 * @param bounds the plot, so the ring around it is left standing
 * @param bottomY the lowest block of the world, which is the one course this leaves alone
 * @param groundY the floor, which is the course above the highest one this writes
 * @param pattern the materials in the order they repeat
 * @param tile how many blocks wide one square of the pattern is, at least one
 */
@NullMarked
public record GroundPlan(PlotBounds bounds, int bottomY, int groundY, List<String> pattern, int tile, BuildShape shape)
        implements BlockPlan {

    /** The ground under one plot. */
    public GroundPlan(PlotBounds bounds, int bottomY, int groundY, List<String> pattern, int tile) {
        this(bounds, bottomY, groundY, pattern, tile, BuildShape.of(bounds));
    }

    public GroundPlan {
        Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(pattern, "pattern");
        if (pattern.isEmpty()) {
            throw new IllegalArgumentException("a ground pattern names no material");
        }
        if (tile < 1) {
            throw new IllegalArgumentException("a pattern square is at least one block wide, got " + tile);
        }
        if (groundY <= bottomY) {
            throw new IllegalArgumentException("a world whose floor is its bottom has no ground to set");
        }
        pattern = List.copyOf(pattern);
    }

    @Override
    public int lowestY() {
        return bottomY + 1;
    }

    @Override
    public int highestY() {
        return groundY - 1;
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (y <= bottomY || y >= groundY) {
            return Optional.empty();
        }
        if (!bounds.contains(blockX, blockZ) || shape.isEdge(blockX, blockZ)) {
            return Optional.empty();
        }
        int column = Math.floorDiv(blockX - shape.minX(), tile);
        int row = Math.floorDiv(blockZ - shape.minZ(), tile);
        return Optional.of(pattern.get(Math.floorMod(column + row, pattern.size())));
    }
}
