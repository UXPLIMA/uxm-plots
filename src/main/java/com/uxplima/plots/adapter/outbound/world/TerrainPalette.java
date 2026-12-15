package com.uxplima.plots.adapter.outbound.world;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import com.uxplima.plots.domain.world.PlotTerrain;

public final class TerrainPalette {

    private final PlotTerrain terrain;
    private final int bottomY;

    private final Material[] insidePlot;

    private final Material[] plotWall;
    private final Material[] road;
    private final Material claimedWallTop;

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

    public static TerrainPalette of(PlotTerrain terrain) {
        Objects.requireNonNull(terrain, "terrain");
        int bottomY = terrain.spec().layers().bottomY();
        int height = terrain.wallTopY() - bottomY + 1;
        Material[] insidePlot = new Material[height];
        Material[] plotWall = new Material[height];
        Material[] road = new Material[height];

        com.uxplima.plots.domain.PlotGrid grid = terrain.spec().grid();
        com.uxplima.plots.domain.PlotBounds bounds = grid.bounds(new com.uxplima.plots.domain.PlotCoordinates(0, 0));
        int insideX = bounds.minX() + grid.plotSize() / 2;
        int wallX = bounds.minX();
        int roadX = bounds.maxX() + 1;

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

    public PlotTerrain terrain() {
        return terrain;
    }

    public int bottomY() {
        return bottomY;
    }

    public int topY() {
        return bottomY + insidePlot.length - 1;
    }

    public int lowestY() {
        return terrain.lowestY();
    }

    public int highestY() {
        return terrain.highestY();
    }

    public @org.jspecify.annotations.Nullable BlockData designedAt(int blockX, int y, int blockZ) {
        int index = terrain.designIndexAt(blockX, y, blockZ);
        return index < 0 ? null : designed[index];
    }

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
