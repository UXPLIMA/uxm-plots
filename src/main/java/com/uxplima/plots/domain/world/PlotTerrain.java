package com.uxplima.plots.domain.world;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotGrid;
import org.jspecify.annotations.NullMarked;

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

    public PlotTerrain plain() {
        if (design().name().isEmpty()) {
            return this;
        }
        PlotWorldSpec.Shape shape = spec.shape();
        return new PlotTerrain(spec.withShape(new PlotWorldSpec.Shape(
                shape.grid(), shape.layers(), shape.walls(), shape.roadMaterial(), shape.biome(), "")));
    }

    public int floorY() {
        return layers().bottomY();
    }

    public int wallTopY() {
        return layers().walkableY();
    }

    public int groundY() {
        return layers().topY();
    }

    public int lowestY() {
        if (design().isEmpty()) {
            return layers().bottomY();
        }
        return Math.min(layers().bottomY(), designBottomY());
    }

    public int highestY() {
        if (design().isEmpty()) {
            return wallTopY();
        }
        return Math.max(wallTopY(), designBottomY() + design().height() - 1);
    }

    private int designBottomY() {
        return groundY() - design().ground();
    }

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

    public Optional<String> designedAt(int blockX, int y, int blockZ) {
        int index = designIndexAt(blockX, y, blockZ);
        return index < 0 ? Optional.empty() : Optional.of(design().palette().get(index));
    }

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

    private Optional<String> road(int y) {
        if (y == wallTopY()) {
            return Optional.empty();
        }
        if (y == groundY()) {
            return Optional.of(spec.roadMaterial());
        }
        return layers().materialAt(y);
    }

    public Optional<String> wall(int y, boolean claimed) {
        if (y == wallTopY()) {
            return Optional.of(spec.walls().topFor(claimed));
        }
        if (y == groundY()) {
            return Optional.of(spec.walls().body());
        }
        return layers().materialAt(y);
    }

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

    public boolean isClaimMarker(int blockX, int y, int blockZ) {
        Optional<String> designed = designedAt(blockX, y, blockZ);
        if (designed.isPresent()) {
            return isMarker(designed.get()) && grid().isPlotEdge(blockX, blockZ);
        }
        return isWallTop(blockX, y, blockZ);
    }

    public boolean isWallTop(int blockX, int y, int blockZ) {
        return y == wallTopY() && grid().isPlotEdge(blockX, blockZ);
    }

    private boolean isMarker(String state) {
        return blockType(state).equals(blockType(spec.walls().unclaimedTop()));
    }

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
