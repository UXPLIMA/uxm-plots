package com.uxplima.plots.adapter.outbound.world;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import com.uxplima.plots.domain.world.PlotTerrain;

/**
 * The world's materials, resolved once and laid out as three columns of blocks.
 *
 * <p>The generator asks {@link PlotTerrain} what belongs at a position, and that answer is a material name.
 * Turning a name into a {@link Material} is a map lookup and a string comparison, and the generator does it
 * once per block in every chunk it writes, which on a pre generation run is tens of millions of times. So it
 * happens here instead: every column a plot world has is resolved at boot into an array indexed by height,
 * and generation becomes an array read.
 *
 * <p>A world with a design has a fourth column of sorts: the design's own blocks, each a whole block state,
 * resolved once into block data. The generator asks the terrain which of them stands at a position, which is
 * a number, and reads the block data out of an array.
 *
 * <p>An unknown material is refused at construction with its own name in the message. A world that generated
 * air where its bedrock should be would be a world an operator finds out about by falling through it.
 */
public final class TerrainPalette {

    private final PlotTerrain terrain;
    private final int bottomY;

    /** Indexed by height above {@link #bottomY}: what an untouched plot, a wall and a road are made of. */
    private final Material[] insidePlot;

    private final Material[] plotWall;
    private final Material[] road;
    private final Material claimedWallTop;

    /** The design's palette, in the design's order, so the terrain's index reads straight into it. */
    private final BlockData[] designed;

    private TerrainPalette(
            PlotTerrain terrain,
            int bottomY,
            Material[] insidePlot,
            Material[] plotWall,
            Material[] road,
            Material claimedWallTop,
            BlockData[] designed) {
        this.terrain = terrain;
        this.bottomY = bottomY;
        this.insidePlot = insidePlot;
        this.plotWall = plotWall;
        this.road = road;
        this.claimedWallTop = claimedWallTop;
        this.designed = designed;
    }

    /**
     * Resolve every material this world names.
     *
     * @throws IllegalArgumentException when the server has no block by one of those names, naming it
     */
    public static TerrainPalette of(PlotTerrain terrain) {
        Objects.requireNonNull(terrain, "terrain");
        int bottomY = terrain.spec().layers().bottomY();
        int height = terrain.wallTopY() - bottomY + 1;
        Material[] insidePlot = new Material[height];
        Material[] plotWall = new Material[height];
        Material[] road = new Material[height];

        // One column of each kind is enough to describe the whole world, so the sample positions are the
        // middle of a plot, the corner of the same plot and the road beside it.
        com.uxplima.plots.domain.PlotGrid grid = terrain.spec().grid();
        com.uxplima.plots.domain.PlotBounds bounds = grid.bounds(new com.uxplima.plots.domain.PlotCoordinates(0, 0));
        int insideX = bounds.minX() + grid.plotSize() / 2;
        int wallX = bounds.minX();
        int roadX = bounds.maxX() + 1;

        // The plain world's columns: a design's blocks are read on their own, below.
        PlotTerrain plain = terrain.plain();
        for (int index = 0; index < height; index++) {
            int y = bottomY + index;
            insidePlot[index] = resolve(plain.materialAt(insideX, y, insideX, false));
            plotWall[index] = resolve(plain.materialAt(wallX, y, insideX, false));
            road[index] = grid.roadSize() == 0 ? Material.AIR : resolve(plain.materialAt(roadX, y, roadX, false));
        }
        Material claimedWallTop = resolve(plain.materialAt(wallX, plain.wallTopY(), insideX, true));
        java.util.List<String> states = terrain.spec().design().palette();
        BlockData[] designed = new BlockData[states.size()];
        for (int index = 0; index < designed.length; index++) {
            designed[index] = state(states.get(index));
        }
        return new TerrainPalette(terrain, bottomY, insidePlot, plotWall, road, claimedWallTop, designed);
    }

    /** The terrain this palette was built from, so a caller that has one has both. */
    public PlotTerrain terrain() {
        return terrain;
    }

    /** The lowest block this palette describes. */
    public int bottomY() {
        return bottomY;
    }

    /** The highest block this palette describes, which is the top of a plot wall. */
    public int topY() {
        return bottomY + insidePlot.length - 1;
    }

    /** The lowest block the generator writes, which a design can take below the layers. */
    public int lowestY() {
        return terrain.lowestY();
    }

    /** The highest block the generator writes, which a design can take above the walls. */
    public int highestY() {
        return terrain.highestY();
    }

    /** The design's block at a position, or null where the plain world stands. */
    public @org.jspecify.annotations.Nullable BlockData designedAt(int blockX, int y, int blockZ) {
        int index = terrain.designIndexAt(blockX, y, blockZ);
        return index < 0 ? null : designed[index];
    }

    /**
     * The block at a position, or {@link Material#AIR}.
     *
     * <p>Air rather than an empty optional: the caller writes what it is given, and a chunk that is being
     * generated is air already, so the two are the same answer with one fewer object.
     */
    public Material materialAt(int blockX, int y, int blockZ, boolean claimed) {
        if (y < bottomY || y > topY()) {
            return Material.AIR;
        }
        int index = y - bottomY;
        if (terrain.spec().grid().plotAt(blockX, blockZ).isEmpty()) {
            return road[index];
        }
        if (!terrain.spec().grid().isPlotEdge(blockX, blockZ)) {
            return insidePlot[index];
        }
        return claimed && y == terrain.wallTopY() ? claimedWallTop : plotWall[index];
    }

    private static BlockData state(String state) {
        try {
            return Bukkit.createBlockData(state);
        } catch (IllegalArgumentException unknown) {
            throw new IllegalArgumentException("its design names a block this server does not have, \"" + state + "\"");
        }
    }

    private static Material resolve(Optional<String> name) {
        if (name.isEmpty()) {
            return Material.AIR;
        }
        Material material = Material.matchMaterial(name.get());
        if (material == null) {
            throw new IllegalArgumentException("this server has no block called \"" + name.get() + "\"");
        }
        if (!material.isBlock()) {
            throw new IllegalArgumentException("\"" + name.get() + "\" is an item and not a block");
        }
        return material;
    }
}
