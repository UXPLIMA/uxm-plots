package com.uxplima.plots.domain.world;

import java.util.Locale;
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
 * <p>A world with a {@link WorldDesign} is the plain world with the design laid over it: where the design
 * names a block that block stands, and everywhere else the layers, walls and road do. The design's own air
 * is named, as {@code minecraft:air}, because it is a choice: a road cut down into the ground, a gap between
 * two islands.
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

    private WorldDesign design() {
        return spec.design();
    }

    /**
     * The same world without its design: the layers, the walls and the road alone.
     *
     * <p>What a design is measured against when one is saved, and what the generator reads its three plain
     * columns from.
     */
    public PlotTerrain plain() {
        if (design().name().isEmpty()) {
            return this;
        }
        PlotWorldSpec.Shape shape = spec.shape();
        return new PlotTerrain(spec.withShape(new PlotWorldSpec.Shape(
                shape.grid(), shape.layers(), shape.walls(), shape.roadMaterial(), shape.biome(), "")));
    }

    /** The height the top of a plot's wall sits at, which is one above the ground everywhere else. */
    public int floorY() {
        return layers().bottomY();
    }

    public int wallTopY() {
        return layers().walkableY();
    }

    /** The height a player stands on, on a plot or on a road. */
    public int groundY() {
        return layers().topY();
    }

    /** The lowest block anything in this world is made of: the layers' bottom, or the design's when it is deeper. */
    public int lowestY() {
        if (design().isEmpty()) {
            return layers().bottomY();
        }
        return Math.min(layers().bottomY(), designBottomY());
    }

    /** The highest block anything in this world is made of: the wall's top, or the design's when it is taller. */
    public int highestY() {
        if (design().isEmpty()) {
            return wallTopY();
        }
        return Math.max(wallTopY(), designBottomY() + design().height() - 1);
    }

    private int designBottomY() {
        return groundY() - design().ground();
    }

    /**
     * Which entry of the design's palette stands at a position, or -1 where the design leaves it to the plain
     * world.
     *
     * <p>The generator's question, asked once per block, so it is a number and not a string in a box.
     */
    public int designIndexAt(int blockX, int y, int blockZ) {
        WorldDesign design = design();
        if (design.isEmpty()) {
            return -1;
        }
        int cell = grid().cellSize();
        int column = Math.floorMod(blockX - grid().originX() + design.plotX(), cell);
        int row = Math.floorMod(blockZ - grid().originZ() + design.plotZ(), cell);
        return design.indexAt(column, y - designBottomY(), row);
    }

    /** The design's block at a position, or empty where the plain world stands. */
    public Optional<String> designedAt(int blockX, int y, int blockZ) {
        int index = designIndexAt(blockX, y, blockZ);
        return index < 0 ? Optional.empty() : Optional.of(design().palette().get(index));
    }

    /** The biome the design gives a column, or empty where the world's own biome stands. */
    public Optional<String> designedBiomeAt(int blockX, int blockZ) {
        WorldDesign design = design();
        if (design.isEmpty()) {
            return Optional.empty();
        }
        int cell = grid().cellSize();
        return design.biomeAt(
                Math.floorMod(blockX - grid().originX() + design.plotX(), cell),
                Math.floorMod(blockZ - grid().originZ() + design.plotZ(), cell));
    }

    /**
     * The block at a position, or empty for air the plain world leaves open.
     *
     * @param blockX the block's x
     * @param y the block's height
     * @param blockZ the block's z
     * @param claimed whether the plot this position belongs to has an owner, which changes the claim marker
     *     on its edge and nothing else. A generator writes {@code false}: nothing is owned at the moment a
     *     chunk is made.
     */
    public Optional<String> materialAt(int blockX, int y, int blockZ, boolean claimed) {
        Optional<String> designed = designedAt(blockX, y, blockZ);
        if (designed.isPresent()) {
            if (claimed && isMarker(designed.get()) && grid().isPlotEdge(blockX, blockZ)) {
                return Optional.of(spec.walls().claimedTop());
            }
            return designed;
        }
        return plainAt(blockX, y, blockZ, claimed);
    }

    /** The plain world: the layers, the ring round every plot and the road between them. */
    private Optional<String> plainAt(int blockX, int y, int blockZ, boolean claimed) {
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
     * What the ring round a plot is made of at one height, for a merge closing a build across a road.
     *
     * <p>The design's ring, read at the plot's corner, where the design draws one; the plain wall where it
     * does not. The corner because every design that draws a ring draws it there, and a closing wall that
     * matched one side of the ring and not the other would look like a mistake.
     */
    public Optional<String> ringAt(int y, boolean claimed) {
        WorldDesign design = design();
        if (!design.isEmpty()) {
            Optional<String> designed = design.blockAt(design.plotX(), y - designBottomY(), design.plotZ());
            if (designed.isPresent()) {
                return claimed && isMarker(designed.get())
                        ? Optional.of(spec.walls().claimedTop())
                        : designed;
            }
        }
        return wall(y, claimed);
    }

    /**
     * What the inside of a plot is made of at one height, for a merge turning a road into plot.
     *
     * <p>The design's middle of a plot where it draws one, so a road two islands are joined across is filled
     * with island and not with a slab of the layers; the layers, and air above them, where it does not.
     */
    public Optional<String> insideAt(int y) {
        WorldDesign design = design();
        if (!design.isEmpty()) {
            Optional<String> designed = design.blockAt(
                    design.plotX() + design.plotSize() / 2,
                    y - designBottomY(),
                    design.plotZ() + design.plotSize() / 2);
            if (designed.isPresent()) {
                return designed;
            }
        }
        return y > groundY() ? Optional.empty() : layers().materialAt(y);
    }

    /**
     * Whether a position is a block that changes when its plot is claimed.
     *
     * <p>In the plain world that is the one block on top of the ring. A design moves it: any block of its own
     * on a plot's edge that is the world's unclaimed top is a marker, and a claim turns it into the claimed
     * top. A design that puts something else on top of the ring has no marker there, which is how a castle
     * keeps its battlements when somebody moves in.
     *
     * <p>The claim repaints the markers rather than the plot, and the markers are thousands of blocks fewer
     * than the plot. Asking this first is what keeps a claim from being a chunk rewrite.
     */
    public boolean isClaimMarker(int blockX, int y, int blockZ) {
        Optional<String> designed = designedAt(blockX, y, blockZ);
        if (designed.isPresent()) {
            return isMarker(designed.get()) && grid().isPlotEdge(blockX, blockZ);
        }
        return isWallTop(blockX, y, blockZ);
    }

    /** Whether a position is the one block of the plain wall that changes when a plot is claimed. */
    public boolean isWallTop(int blockX, int y, int blockZ) {
        return y == wallTopY() && grid().isPlotEdge(blockX, blockZ);
    }

    private boolean isMarker(String state) {
        return blockType(state).equals(blockType(spec.walls().unclaimedTop()));
    }

    /**
     * The block a state is of, without its namespace or its properties, so {@code STONE_SLAB} and
     * {@code minecraft:stone_slab[type=bottom]} are the same block.
     */
    static String blockType(String state) {
        String type = state;
        int properties = type.indexOf('[');
        if (properties >= 0) {
            type = type.substring(0, properties);
        }
        int namespace = type.indexOf(':');
        if (namespace >= 0) {
            type = type.substring(namespace + 1);
        }
        return type.trim().toLowerCase(Locale.ROOT);
    }
}
