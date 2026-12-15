package com.uxplima.plots.adapter.outbound.world;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import com.uxplima.uxmlib.schematic.PaletteIndices;
import com.uxplima.uxmlib.schematic.Schematic;
import com.uxplima.uxmlib.schematic.SchematicBiomes;
import com.uxplima.uxmlib.schematic.SchematicBlockEntity;
import com.uxplima.uxmlib.schematic.Vec3i;
import com.uxplima.uxmlib.schematic.format.SpongeSchematicReader;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class PlotSquaredTemplate {

    static final long MOST = 64L * 1024 * 1024;

    private static final String SETTINGS = "templates/tmp-data.yml";
    private static final String STRUCTURE_VOID = DesignFiles.STRUCTURE_VOID;

    private PlotSquaredTemplate() {}

    public record Settings(
            int plotWidth,
            int roadWidth,
            int plotHeight,
            int roadHeight,
            int wallHeight,
            int minGenHeight,
            int maxGenHeight,
            String floor,
            String filling,
            boolean bedrock,
            String roadBlock,
            String wallFilling,
            String wallBlock,
            String wallClaimed,
            String biome) {

        public int plotSize() {
            return plotWidth + 2;
        }

        public int roadSize() {
            return roadWidth - 2;
        }
    }

    public record Imported(Settings settings, Schematic design) {}

    public static Imported read(InputStream zip, UnaryOperator<String> quarterTurn) throws IOException {
        Map<String, byte[]> entries = entries(zip);
        byte[] yaml = entries.get(SETTINGS);
        if (yaml == null) {
            throw new IllegalArgumentException("it is not a PlotSquared template: it has no " + SETTINGS);
        }
        Settings settings = settings(new String(yaml, StandardCharsets.UTF_8));
        @Nullable Schematic side = schematic(entries, "sideroad");
        @Nullable Schematic crossing = schematic(entries, "intersection");
        @Nullable Schematic plot = schematic(entries, "plot");
        if (side == null && crossing == null && plot == null) {
            boolean legacy = entries.keySet().stream().anyMatch(name -> name.endsWith(".schematic"));
            throw new IllegalArgumentException(
                    legacy
                            ? "its schematics are in the old .schematic format; use the template made for 1.13 or later"
                            : "it holds no road or plot schematic");
        }
        if ((side == null) != (crossing == null)) {
            throw new IllegalArgumentException("it holds a side road without an intersection, or the other way round");
        }
        return new Imported(settings, assemble(settings, side, crossing, plot, quarterTurn));
    }

    private static Map<String, byte[]> entries(InputStream zip) throws IOException {
        Map<String, byte[]> entries = new HashMap<>();
        try (ZipInputStream in = new ZipInputStream(zip)) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                long total = 0;
                int read;
                while ((read = in.read(buffer)) > 0) {
                    total += read;
                    if (total > MOST) {
                        throw new IllegalArgumentException(
                                "its entry " + entry.getName() + " is too large to be a road");
                    }
                    out.write(buffer, 0, read);
                }
                entries.put(entry.getName().replace('\\', '/'), out.toByteArray());
            }
        }
        return entries;
    }

    private static @Nullable Schematic schematic(Map<String, byte[]> entries, String name) throws IOException {
        for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
            String path = entry.getKey();
            if (path.startsWith("schematics/GEN_ROAD_SCHEMATIC/") && path.endsWith("/" + name + ".schem")) {
                return SpongeSchematicReader.withDefaults().read(new ByteArrayInputStream(entry.getValue()));
            }
        }
        return null;
    }

    static Settings settings(String yaml) {
        YamlConfiguration file = new YamlConfiguration();
        try {
            file.loadFromString(yaml);
        } catch (InvalidConfigurationException unreadable) {
            throw new IllegalArgumentException("its settings could not be read: " + unreadable.getMessage());
        }
        int roadWidth = file.getInt("road.width", 7);
        if (roadWidth < 2) {
            throw new IllegalArgumentException(
                    "its road is " + roadWidth + " wide, which leaves no room for the two walls either side of it");
        }
        int plotWidth = file.getInt("plot.size", 42);
        if (plotWidth < 1) {
            throw new IllegalArgumentException("its plots are " + plotWidth + " wide");
        }
        return new Settings(
                plotWidth,
                roadWidth,
                file.getInt("plot.height", 62),
                file.getInt("road.height", 62),
                file.getInt("wall.height", 62),
                file.getInt("world.min_gen_height", -64),
                file.getInt("world.max_gen_height", 319),
                block(file.getString("plot.floor"), "grass_block"),
                block(file.getString("plot.filling"), "stone"),
                file.getBoolean("plot.bedrock", true),
                block(file.getString("road.block"), "quartz_block"),
                block(file.getString("wall.filling"), "stone"),
                block(file.getString("wall.block"), "stone_slab"),
                block(file.getString("wall.block_claimed"), "sandstone_slab"),
                biome(file.getString("plot.biome")));
    }

    static String block(@Nullable String written, String fallback) {
        if (written == null || written.isBlank()) {
            return fallback;
        }
        String first = written.split(",", -1)[0].trim();
        int weight = first.indexOf(':', first.startsWith("minecraft:") ? "minecraft:".length() : 0);
        if (weight >= 0 && first.substring(weight + 1).chars().allMatch(Character::isDigit)) {
            first = first.substring(0, weight);
        }
        first = first.toLowerCase(Locale.ROOT);
        return first.startsWith("minecraft:") ? first.substring("minecraft:".length()) : first;
    }

    private static String biome(@Nullable String written) {
        if (written == null || written.isBlank()) {
            return "plains";
        }
        String biome = written.trim().toLowerCase(Locale.ROOT);
        return biome.startsWith("minecraft:") ? biome.substring("minecraft:".length()) : biome;
    }

    static Schematic assemble(
            Settings settings,
            @Nullable Schematic side,
            @Nullable Schematic crossing,
            @Nullable Schematic plot,
            UnaryOperator<String> quarterTurn) {
        int cell = settings.plotWidth() + settings.roadWidth();
        int road = settings.roadWidth();
        int lowerWall = (road & 1) == 0 ? road / 2 - 1 : road / 2;
        int upperWall = lowerWall + settings.plotWidth() + 1;
        int shift = road / 2;
        int oddShift = road & 1;
        int plotCorner = settings.roadSize() / 2;

        int worldHeight = settings.maxGenHeight() - settings.minGenHeight() + 1;
        int start = Math.min(settings.wallHeight(), Math.min(settings.plotHeight(), settings.roadHeight()));
        int plotY = settings.plotHeight() - start;
        int roadWall = Math.min(settings.roadHeight(), settings.wallHeight());
        int roadY = roadWall - start;
        if (plot != null && plot.height() == worldHeight) {
            start = settings.minGenHeight();
            plotY = 0;
        }
        if (side != null && crossing != null) {
            int roadSchematic = Math.max(side.height(), crossing.height());
            if (roadSchematic == worldHeight) {
                start = settings.minGenHeight();
                roadY = 0;
                if (plot != null && plot.height() != worldHeight) {
                    plotY = settings.plotHeight() - start;
                }
            } else {
                roadY = roadWall - start;
            }
        }

        Cell laid = new Cell(cell, lowerWall, upperWall, plotCorner, plot != null);
        if (plot != null) {
            int centreX = (settings.plotWidth() - plot.width()) / 2;
            int centreZ = (settings.plotWidth() - plot.length()) / 2;
            for (int x = 0; x < plot.width(); x++) {
                for (int z = 0; z < plot.length(); z++) {
                    for (int y = 0; y < plot.height(); y++) {
                        laid.put(
                                x + shift + oddShift + centreX,
                                start + plotY + y,
                                z + shift + oddShift + centreZ,
                                plot.blockAt(x, y, z),
                                entityAt(plot, x, y, z));
                    }
                    String biome = biomeAt(plot, x, z);
                    if (biome != null) {
                        laid.biome(x + shift + oddShift + centreX, z + shift + oddShift + centreZ, biome);
                    }
                }
            }
        }
        if (side != null && crossing != null) {
            for (int x = 0; x < side.width(); x++) {
                for (int z = 0; z < side.length(); z++) {
                    for (int y = 0; y < side.height(); y++) {
                        String state = side.blockAt(x, y, z);
                        @Nullable SchematicBlockEntity entity = entityAt(side, x, y, z);
                        laid.put(x - shift, start + roadY + y, z + shift + oddShift, state, entity);
                        laid.put(
                                z + shift + oddShift,
                                start + roadY + y,
                                shift - x + (oddShift - 1),
                                STRUCTURE_VOID.equals(state) ? state : quarterTurn.apply(state),
                                entity);
                    }
                    String biome = biomeAt(side, x, z);
                    if (biome != null) {
                        laid.biome(x - shift, z + shift + oddShift, biome);
                        laid.biome(z + shift + oddShift, shift - x + (oddShift - 1), biome);
                    }
                }
            }
            for (int x = 0; x < crossing.width(); x++) {
                for (int z = 0; z < crossing.length(); z++) {
                    for (int y = 0; y < crossing.height(); y++) {
                        laid.put(
                                x - shift,
                                start + roadY + y,
                                z - shift,
                                crossing.blockAt(x, y, z),
                                entityAt(crossing, x, y, z));
                    }
                    String biome = biomeAt(crossing, x, z);
                    if (biome != null) {
                        laid.biome(x - shift, z - shift, biome);
                    }
                }
            }
        }
        Schematic source = side != null ? side : Objects.requireNonNull(plot);
        return laid.toSchematic(settings, source.dataVersion());
    }

    private static @Nullable String biomeAt(Schematic schematic, int x, int z) {
        if (schematic.biomes().isEmpty()) {
            return null;
        }
        SchematicBiomes biomes = schematic.biomes().get();
        int index = biomes.indexAt(schematic.indexOf(x, 0, z), schematic.width(), schematic.length());
        return index < 0 || index >= biomes.palette().size()
                ? null
                : biomes.palette().get(index);
    }

    private static @Nullable SchematicBlockEntity entityAt(Schematic schematic, int x, int y, int z) {
        for (SchematicBlockEntity entity : schematic.blockEntities()) {
            Vec3i pos = entity.pos();
            if (pos.x() == x && pos.y() == y && pos.z() == z) {
                return entity;
            }
        }
        return null;
    }

    private static final class Cell {

        private final int cell;
        private final int lowerWall;
        private final int upperWall;
        private final int plotCorner;
        private final boolean plotSchematic;
        private final Map<Long, String> blocks = new LinkedHashMap<>();
        private final Map<Long, SchematicBlockEntity> entities = new HashMap<>();
        private final Map<Integer, String> biomes = new HashMap<>();
        private int lowest = Integer.MAX_VALUE;
        private int highest = Integer.MIN_VALUE;

        Cell(int cell, int lowerWall, int upperWall, int plotCorner, boolean plotSchematic) {
            this.cell = cell;
            this.lowerWall = lowerWall;
            this.upperWall = upperWall;
            this.plotCorner = plotCorner;
            this.plotSchematic = plotSchematic;
        }

        void put(int relativeX, int y, int relativeZ, String state, @Nullable SchematicBlockEntity entity) {
            int x = Math.floorMod(relativeX, cell);
            int z = Math.floorMod(relativeZ, cell);
            if (!plotSchematic && insidePlot(x) && insidePlot(z)) {
                return;
            }
            int column = Math.floorMod(x - lowerWall + plotCorner, cell);
            int row = Math.floorMod(z - lowerWall + plotCorner, cell);
            long key = key(column, y, row);
            blocks.put(key, state);
            if (entity == null) {
                entities.remove(key);
            } else {
                entities.put(key, entity);
            }
            lowest = Math.min(lowest, y);
            highest = Math.max(highest, y);
        }

        void biome(int relativeX, int relativeZ, String biome) {
            int x = Math.floorMod(relativeX, cell);
            int z = Math.floorMod(relativeZ, cell);
            int column = Math.floorMod(x - lowerWall + plotCorner, cell);
            int row = Math.floorMod(z - lowerWall + plotCorner, cell);
            biomes.put(column + row * cell, biome.toLowerCase(Locale.ROOT));
        }

        private boolean insidePlot(int relative) {
            return relative > lowerWall && relative < upperWall;
        }

        private static long key(int column, int y, int row) {
            return ((long) column << 42) | (((long) y & 0x1FFFFF) << 21) | (row & 0x1FFFFF);
        }

        Schematic toSchematic(Settings settings, int dataVersion) {
            if (blocks.isEmpty()) {
                throw new IllegalArgumentException("its schematics are empty");
            }
            int height = highest - lowest + 1;
            Schematic.Builder builder = Schematic.builder(cell, height, cell).dataVersion(dataVersion);
            for (int y = 0; y < height; y++) {
                for (int row = 0; row < cell; row++) {
                    for (int column = 0; column < cell; column++) {
                        String state = blocks.get(key(column, lowest + y, row));
                        builder.block(column, y, row, state == null ? STRUCTURE_VOID : state);
                        SchematicBlockEntity entity = entities.get(key(column, lowest + y, row));
                        if (entity != null) {
                            builder.blockEntity(
                                    new SchematicBlockEntity(new Vec3i(column, y, row), entity.id(), entity.data()));
                        }
                    }
                }
            }
            columnBiomes(settings).ifPresent(builder::biomes);
            builder.metadata(DesignFiles.metadata(
                    settings.plotSize(), settings.roadSize(), plotCorner, plotCorner, settings.plotHeight() - lowest));
            return builder.build();
        }

        private java.util.Optional<SchematicBiomes> columnBiomes(Settings settings) {
            String plain = "minecraft:" + settings.biome();
            boolean differs = biomes.values().stream().anyMatch(biome -> !biome.equals(plain));
            if (!differs) {
                return java.util.Optional.empty();
            }
            List<String> palette = new java.util.ArrayList<>(List.of(plain));
            PaletteIndices indices = PaletteIndices.of(cell * cell);
            for (Map.Entry<Integer, String> column : biomes.entrySet()) {
                int index = palette.indexOf(column.getValue());
                if (index < 0) {
                    palette.add(column.getValue());
                    index = palette.size() - 1;
                }
                indices.set(column.getKey(), index);
            }
            return java.util.Optional.of(SchematicBiomes.perColumn(palette, indices));
        }
    }
}
