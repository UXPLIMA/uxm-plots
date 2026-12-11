package com.uxplima.plots.domain.world;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotGrid;
import org.jspecify.annotations.NullMarked;

/**
 * What block belongs at one position in a plot world.
 *
 * <p>This is the whole of the world generator, minus the part that names a server type. The generator asks
 * it once per block and writes down the answer, and the plugin asks it again whenever it repaints a plot,
 * paints a wall a different colour because the plot was claimed, or resets a plot to how it was generated.
 * One answer, one place: a reset that disagreed with the generator would leave a plot that looks nothing
 * like its neighbours.
 *
 * <p>It is pure and it names nothing from the server, so every layout question is settled in a test rather
 * than on a running world, which is the only way to check the negative side of the map at all.
 */
@NullMarked
public record PlotTerrain(PlotWorldSpec spec) {

    public PlotTerrain {
        Objects.requireNonNull(spec, "spec");
    }

    private PlotGrid grid() {
        return spec.grid();
    }

    private WorldLayers layers() {
        return spec.layers();
    }

    /** The height the top of a plot's wall sits at, which is one above the ground everywhere else. */
    public int wallTopY() {
        return layers().walkableY();
    }

    /** The height a player stands on, on a plot or on a road. */
    public int groundY() {
        return layers().topY();
    }

    /**
     * The block at a position, or empty for air.
     *
     * @param blockX the block's x
     * @param y the block's height
     * @param blockZ the block's z
     * @param claimed whether the plot this position belongs to has an owner, which changes the one block on
     *     top of its wall and nothing else. A generator writes {@code false}: nothing is owned at the moment
     *     a chunk is made.
     */
    public Optional<String> materialAt(int blockX, int y, int blockZ, boolean claimed) {
        if (y > wallTopY() || y < layers().bottomY()) {
            return Optional.empty();
        }
        Optional<PlotCoordinates> plot = grid().plotAt(blockX, blockZ);
        if (plot.isEmpty()) {
            return road(y);
        }
        if (grid().isPlotEdge(blockX, blockZ)) {
            return wall(y, claimed);
        }
        return y == wallTopY() ? Optional.empty() : layers().materialAt(y);
    }

    /** A road is the ground with its own surface, and nothing above it. */
    private Optional<String> road(int y) {
        if (y == wallTopY()) {
            return Optional.empty();
        }
        if (y == groundY()) {
            return Optional.of(spec.roadMaterial());
        }
        return layers().materialAt(y);
    }

    /**
     * A wall is the ground, then the ring, then the one block that says whether the plot is taken.
     *
     * <p>Public for a merge, which builds the outer wall of a build across the end of a road it opens.
     */
    public Optional<String> wall(int y, boolean claimed) {
        if (y == wallTopY()) {
            return Optional.of(spec.walls().topFor(claimed));
        }
        if (y == groundY()) {
            return Optional.of(spec.walls().body());
        }
        return layers().materialAt(y);
    }

    /**
     * Whether a position is the one block of a wall that changes when a plot is claimed.
     *
     * <p>The claim repaints the ring rather than the plot, and the ring is thousands of blocks smaller than
     * the plot. Asking this first is what keeps a claim from being a chunk rewrite.
     */
    public boolean isWallTop(int blockX, int y, int blockZ) {
        return y == wallTopY() && grid().isPlotEdge(blockX, blockZ);
    }
}
