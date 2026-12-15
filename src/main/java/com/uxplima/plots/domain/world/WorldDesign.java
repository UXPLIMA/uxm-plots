package com.uxplima.plots.domain.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class WorldDesign {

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

    public static WorldDesign named(String name) {
        Objects.requireNonNull(name, "name");
        return new WorldDesign(name, 0, 0, 0, 0, 0, 0, List.of(), new short[0][], new String[0]);
    }

    public static Builder builder(
            String name, int plotSize, int roadSize, int plotX, int plotZ, int ground, int height) {
        return new Builder(name, plotSize, roadSize, plotX, plotZ, ground, height);
    }

    public String name() {
        return name;
    }

    public boolean isEmpty() {
        return height == 0;
    }

    public int plotSize() {
        return plotSize;
    }

    public int roadSize() {
        return roadSize;
    }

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

    public List<String> palette() {
        return palette;
    }

    public boolean fits(int plotSize, int roadSize) {
        return this.plotSize == plotSize && this.roadSize == roadSize;
    }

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

    public Optional<String> blockAt(int column, int layer, int row) {
        int index = indexAt(column, layer, row);
        return index < 0 ? Optional.empty() : Optional.of(palette.get(index));
    }

    public Optional<String> biomeAt(int column, int row) {
        if (column < 0 || row < 0 || column >= cellSize() || row >= cellSize()) {
            return Optional.empty();
        }
        return Optional.ofNullable(biomes[column * cellSize() + row]);
    }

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
