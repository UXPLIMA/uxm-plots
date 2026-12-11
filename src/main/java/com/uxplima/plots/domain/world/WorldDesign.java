package com.uxplima.plots.domain.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * What a world looks like beyond its layers: one cell of the grid, built by hand, laid over every cell.
 *
 * <p>A cell is one plot and its share of the roads, so a design laid over every cell draws every road, every
 * crossing and the ground under every plot. Nothing is turned or mirrored to fill the other roads, which is
 * what lets a design be lopsided on purpose: a pavement on one side, lamps facing one way, an island whose
 * shore is not the same all round.
 *
 * <p>A design names only the blocks that differ from the world's own layers, walls and road. A position it
 * leaves unset is the plain world's, so a design that is all road and no plot leaves every plot as the
 * layers make it, and a design keeps working when an operator later changes the layers under it.
 *
 * <p>It is measured from the world's ground rather than from a height: {@link #ground()} is the layer of the
 * design that sits at the height a player stands on, so a design moves with the ground of the world it is
 * laid over.
 *
 * <p>A design is identified by its name. Two worlds that name the same design share it, and a world records
 * the name it was generated with so it cannot quietly change under the roads it has already drawn.
 */
@NullMarked
public final class WorldDesign {

    /** No design at all: the world is its layers, its walls and its road, as it always was. */
    public static final WorldDesign NONE = named("");

    private static final short UNSET = 0;

    private final String name;
    private final int plotSize;
    private final int roadSize;
    private final int plotX;
    private final int plotZ;
    private final int ground;
    private final int height;
    private final List<String> palette;
    private final short[] @Nullable [] columns;
    private final @Nullable String[] biomes;

    private WorldDesign(
            String name,
            int plotSize,
            int roadSize,
            int plotX,
            int plotZ,
            int ground,
            int height,
            List<String> palette,
            short[] @Nullable [] columns,
            @Nullable String[] biomes) {
        this.name = name;
        this.plotSize = plotSize;
        this.roadSize = roadSize;
        this.plotX = plotX;
        this.plotZ = plotZ;
        this.ground = ground;
        this.height = height;
        this.palette = palette;
        this.columns = columns;
        this.biomes = biomes;
    }

    /**
     * A design known only by its name, with nothing in it.
     *
     * <p>What a world file holds until the design itself is read, and what a world keeps when the file is
     * missing: the world still says which design it was generated with, and draws nothing of it.
     */
    public static WorldDesign named(String name) {
        Objects.requireNonNull(name, "name");
        return new WorldDesign(name, 0, 0, 0, 0, 0, 0, List.of(), new short[0][], new String[0]);
    }

    /**
     * Start a design for a grid.
     *
     * @param name what worlds call it
     * @param plotSize the plot size of the worlds it fits
     * @param roadSize the road size of the worlds it fits
     * @param plotX where, across the cell, the plot's first column is
     * @param plotZ where, down the cell, the plot's first row is
     * @param ground the layer that sits at the world's ground
     * @param height how many layers the design is
     */
    public static Builder builder(
            String name, int plotSize, int roadSize, int plotX, int plotZ, int ground, int height) {
        return new Builder(name, plotSize, roadSize, plotX, plotZ, ground, height);
    }

    public String name() {
        return name;
    }

    /** Whether the design draws nothing, which a world with no design and a design not read yet both do. */
    public boolean isEmpty() {
        return height == 0;
    }

    public int plotSize() {
        return plotSize;
    }

    public int roadSize() {
        return roadSize;
    }

    /** How wide and how long the design is, which is one plot and one road. */
    public int cellSize() {
        return plotSize + roadSize;
    }

    public int plotX() {
        return plotX;
    }

    public int plotZ() {
        return plotZ;
    }

    public int ground() {
        return ground;
    }

    public int height() {
        return height;
    }

    /** Every block the design names, each once, as block states. */
    public List<String> palette() {
        return palette;
    }

    /** Whether this design was made for plots and roads of these sizes, which is the only grid it tiles. */
    public boolean fits(int plotSize, int roadSize) {
        return this.plotSize == plotSize && this.roadSize == roadSize;
    }

    /**
     * Which palette entry a position holds, or -1 where the design leaves the world alone.
     *
     * <p>The generator's question, asked for every block of every chunk, so it answers with a number rather
     * than a string in a box.
     *
     * @param column the position across the cell, 0 to the cell size
     * @param layer the layer, 0 at the bottom of the design
     * @param row the position down the cell, 0 to the cell size
     */
    public int indexAt(int column, int layer, int row) {
        if (layer < 0 || layer >= height || column < 0 || row < 0 || column >= cellSize() || row >= cellSize()) {
            return -1;
        }
        short[] stack = columns[column * cellSize() + row];
        if (stack == null) {
            return -1;
        }
        return stack[layer] - 1;
    }

    /** The block at a position, or empty where the design leaves the world alone. */
    public Optional<String> blockAt(int column, int layer, int row) {
        int index = indexAt(column, layer, row);
        return index < 0 ? Optional.empty() : Optional.of(palette.get(index));
    }

    /** The biome a column is given, or empty where the world's own biome stands. */
    public Optional<String> biomeAt(int column, int row) {
        if (column < 0 || row < 0 || column >= cellSize() || row >= cellSize()) {
            return Optional.empty();
        }
        return Optional.ofNullable(biomes[column * cellSize() + row]);
    }

    /** Whether any column carries a biome of its own. */
    public boolean hasBiomes() {
        for (String biome : biomes) {
            if (biome != null) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return isEmpty()
                ? "WorldDesign[" + name + ", empty]"
                : "WorldDesign[" + name + ", " + cellSize() + "x" + height + "]";
    }

    /** Collects a design block by block. Not safe to share between threads, and used up by {@link #build()}. */
    public static final class Builder {

        private final String name;
        private final int plotSize;
        private final int roadSize;
        private final int plotX;
        private final int plotZ;
        private final int ground;
        private final int height;
        private final int cell;
        private final List<String> palette = new ArrayList<>();
        private final Map<String, Short> indices = new HashMap<>();
        private final short[] @Nullable [] columns;
        private final @Nullable String[] biomes;

        private Builder(String name, int plotSize, int roadSize, int plotX, int plotZ, int ground, int height) {
            this.name = Objects.requireNonNull(name, "name");
            if (name.isBlank()) {
                throw new IllegalArgumentException("a design has a name");
            }
            if (plotSize < 1 || roadSize < 0) {
                throw new IllegalArgumentException(
                        "a design is for plots of at least one block and roads of at least none, got " + plotSize
                                + " and " + roadSize);
            }
            this.cell = plotSize + roadSize;
            if (plotX < 0 || plotZ < 0 || plotX >= cell || plotZ >= cell) {
                throw new IllegalArgumentException("a design's plot starts inside the design, and " + plotX + ", "
                        + plotZ + " is not inside " + cell + " by " + cell);
            }
            if (height < 1) {
                throw new IllegalArgumentException("a design is at least one layer tall, got " + height);
            }
            this.plotSize = plotSize;
            this.roadSize = roadSize;
            this.plotX = plotX;
            this.plotZ = plotZ;
            this.ground = ground;
            this.height = height;
            this.columns = new short[cell * cell][];
            this.biomes = new String[cell * cell];
        }

        /** Set one block, as a block state such as {@code minecraft:oak_stairs[facing=east]}. */
        public Builder block(int column, int layer, int row, String state) {
            Objects.requireNonNull(state, "state");
            check(column, row);
            if (layer < 0 || layer >= height) {
                throw new IllegalArgumentException("layer " + layer + " is outside a design " + height + " tall");
            }
            Short index = indices.get(state);
            if (index == null) {
                if (palette.size() >= Short.MAX_VALUE - 1) {
                    throw new IllegalArgumentException(
                            "a design holds at most " + (Short.MAX_VALUE - 1) + " kinds of block");
                }
                palette.add(state);
                index = (short) palette.size();
                indices.put(state, index);
            }
            int at = column * cell + row;
            short[] stack = columns[at];
            if (stack == null) {
                stack = new short[height];
                columns[at] = stack;
            }
            stack[layer] = index;
            return this;
        }

        /** Give a column a biome of its own, by its key such as {@code minecraft:river}. */
        public Builder biome(int column, int row, String biome) {
            Objects.requireNonNull(biome, "biome");
            check(column, row);
            biomes[column * cell + row] = biome;
            return this;
        }

        private void check(int column, int row) {
            if (column < 0 || row < 0 || column >= cell || row >= cell) {
                throw new IllegalArgumentException(
                        "column " + column + ", row " + row + " is outside a design " + cell + " by " + cell);
            }
        }

        public WorldDesign build() {
            for (int at = 0; at < columns.length; at++) {
                short[] stack = columns[at];
                if (stack != null && isUnset(stack)) {
                    columns[at] = null;
                }
            }
            return new WorldDesign(
                    name, plotSize, roadSize, plotX, plotZ, ground, height, List.copyOf(palette), columns, biomes);
        }

        private static boolean isUnset(short[] stack) {
            for (short entry : stack) {
                if (entry != UNSET) {
                    return false;
                }
            }
            return true;
        }
    }
}
