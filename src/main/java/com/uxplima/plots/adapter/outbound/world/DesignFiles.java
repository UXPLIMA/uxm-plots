package com.uxplima.plots.adapter.outbound.world;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.bukkit.block.data.BlockData;

import com.uxplima.plots.domain.world.WorldDesign;
import com.uxplima.uxmlib.schematic.Schematic;
import com.uxplima.uxmlib.schematic.SchematicBiomes;
import com.uxplima.uxmlib.schematic.SchematicBlockEntity;
import com.uxplima.uxmlib.schematic.SchematicEntity;
import com.uxplima.uxmlib.schematic.Vec3i;
import com.uxplima.uxmlib.schematic.format.SpongeSchematicReader;
import com.uxplima.uxmlib.schematic.format.SpongeSchematicWriter;
import com.uxplima.uxmlib.schematic.nbt.NbtCompound;
import com.uxplima.uxmlib.schematic.paper.BlockStates;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class DesignFiles {

    public static final String FOLDER = "designs";

    public static final String SUFFIX = ".schem";

    static final String META = "UxmPlots";

    static final String STRUCTURE_VOID = "minecraft:structure_void";

    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    private final Path folder;
    private final BlockStates states;
    private final Map<String, Loaded> cache = new ConcurrentHashMap<>();

    public record Loaded(WorldDesign design, DesignDetails details, long modified) {}

    public DesignFiles(Path folder) {
        this(folder, new BlockStates());
    }

    DesignFiles(Path folder, BlockStates states) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.states = Objects.requireNonNull(states, "states");
    }

    public static boolean isName(String name) {
        return NAME.matcher(name).matches();
    }

    public Path fileOf(String name) {
        if (!isName(name)) {
            throw new IllegalArgumentException(
                    "'" + name + "' is not a design name: use lower case letters, digits, - and _, up to 32");
        }
        return folder.resolve(name + SUFFIX);
    }

    public List<String> names() {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(path -> path.getFileName().toString())
                    .filter(file -> file.endsWith(SUFFIX))
                    .map(file -> file.substring(0, file.length() - SUFFIX.length()))
                    .filter(DesignFiles::isName)
                    .sorted()
                    .toList();
        } catch (IOException unreadable) {
            return List.of();
        }
    }

    public Loaded load(String name) {
        Path file = fileOf(name);
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("there is no design called " + name + " in " + FOLDER + "/");
        }
        long modified;
        try {
            modified = Files.getLastModifiedTime(file).toMillis();
        } catch (IOException unreadable) {
            throw new IllegalArgumentException("the design " + name + " could not be read: " + unreadable.getMessage());
        }
        Loaded known = cache.get(name);
        if (known != null && known.modified() == modified) {
            return known;
        }
        Schematic schematic;
        try (InputStream in = Files.newInputStream(file)) {
            schematic = SpongeSchematicReader.withDefaults().read(in);
        } catch (IOException unreadable) {
            throw new IllegalArgumentException("the design " + name + " could not be read: " + unreadable.getMessage());
        }
        Loaded loaded = read(name, schematic, modified);
        cache.put(name, loaded);
        return loaded;
    }

    public record Grid(int plotSize, int roadSize) {}

    public Grid grid(String name) {
        Path file = fileOf(name);
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("there is no design called " + name + " in " + FOLDER + "/");
        }
        try (InputStream in = Files.newInputStream(file)) {
            NbtCompound meta = note(name, SpongeSchematicReader.withDefaults().read(in));
            return new Grid(required(meta, "PlotSize", name), required(meta, "RoadSize", name));
        } catch (IOException unreadable) {
            throw new IllegalArgumentException("the design " + name + " could not be read: " + unreadable.getMessage());
        }
    }

    public Optional<DesignDetails> details(String name) {
        return Optional.ofNullable(cache.get(name)).map(Loaded::details);
    }

    public void write(String name, Schematic schematic) throws IOException {
        Path file = fileOf(name);
        Files.createDirectories(folder);
        Path partial = folder.resolve(name + SUFFIX + ".part");
        try (OutputStream out = Files.newOutputStream(partial)) {
            SpongeSchematicWriter.write(schematic, out);
        }
        Files.move(partial, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        cache.remove(name);
    }

    public static NbtCompound metadata(int plotSize, int roadSize, int plotX, int plotZ, int ground) {
        return NbtCompound.builder()
                .put(
                        META,
                        NbtCompound.builder()
                                .putInt("PlotSize", plotSize)
                                .putInt("RoadSize", roadSize)
                                .putInt("PlotX", plotX)
                                .putInt("PlotZ", plotZ)
                                .putInt("Ground", ground)
                                .build())
                .build();
    }

    private static NbtCompound note(String name, Schematic schematic) {
        return schematic
                .metadata()
                .compound(META)
                .orElseThrow(() -> new IllegalArgumentException("the file " + name + SUFFIX
                        + " is a schematic but not a design: save a design in game, or import"
                        + " one, so it says which plot size it is for"));
    }

    private Loaded read(String name, Schematic schematic, long modified) {
        NbtCompound meta = note(name, schematic);
        int plotSize = required(meta, "PlotSize", name);
        int roadSize = required(meta, "RoadSize", name);
        int cell = plotSize + roadSize;
        if (schematic.width() != cell || schematic.length() != cell) {
            throw new IllegalArgumentException("the design " + name + " is " + schematic.width() + " by "
                    + schematic.length() + ", and a design for plots of " + plotSize + " and roads of " + roadSize
                    + " is " + cell + " by " + cell);
        }
        WorldDesign.Builder builder = WorldDesign.builder(
                name,
                plotSize,
                roadSize,
                required(meta, "PlotX", name),
                required(meta, "PlotZ", name),
                required(meta, "Ground", name),
                schematic.height());
        BlockStates.Resolved resolved = states.resolve(schematic.palette(), schematic.dataVersion());
        if (!resolved.unknown().isEmpty()) {
            List<String> unknown = new ArrayList<>(resolved.unknown());
            unknown.remove(STRUCTURE_VOID);
            if (!unknown.isEmpty()) {
                throw new IllegalArgumentException("the design " + name + " names blocks this server does not have: "
                        + String.join(", ", unknown.subList(0, Math.min(5, unknown.size()))));
            }
        }
        String[] current = new String[schematic.palette().size()];
        for (int index = 0; index < current.length; index++) {
            String written = schematic.palette().get(index);
            BlockData data = resolved.at(index);
            current[index] = STRUCTURE_VOID.equals(written) || data == null ? STRUCTURE_VOID : data.getAsString();
        }
        for (int layer = 0; layer < schematic.height(); layer++) {
            for (int row = 0; row < cell; row++) {
                for (int column = 0; column < cell; column++) {
                    String state = current[schematic.paletteIndexAt(schematic.indexOf(column, layer, row))];
                    if (!STRUCTURE_VOID.equals(state)) {
                        builder.block(column, layer, row, state);
                    }
                }
            }
        }
        int ground = required(meta, "Ground", name);
        schematic.biomes().ifPresent(biomes -> columnBiomes(builder, schematic, biomes, cell, ground));
        return new Loaded(
                builder.build(),
                new DesignDetails(placed(schematic), schematic.entities(), schematic.dataVersion()),
                modified);
    }

    private static void columnBiomes(
            WorldDesign.Builder builder, Schematic schematic, SchematicBiomes biomes, int cell, int ground) {
        int layer = biomes.perColumn() ? 0 : Math.max(0, Math.min(schematic.height() - 1, ground));
        for (int row = 0; row < cell; row++) {
            for (int column = 0; column < cell; column++) {
                int index = biomes.indexAt(schematic.indexOf(column, layer, row), cell, cell);
                if (index >= 0 && index < biomes.palette().size()) {
                    builder.biome(column, row, biomes.palette().get(index).toLowerCase(Locale.ROOT));
                }
            }
        }
    }

    private static int required(NbtCompound meta, String key, String name) {
        return meta.intValue(key)
                .orElseThrow(() -> new IllegalArgumentException(
                        "the design " + name + " does not say its " + key + ", so it cannot be laid over a world"));
    }

    private static List<Placed> placed(Schematic schematic) {
        List<Placed> placed = new ArrayList<>();
        for (SchematicBlockEntity entity : schematic.blockEntities()) {
            Vec3i pos = entity.pos();
            if (schematic.contains(pos)) {
                placed.add(new Placed(entity, schematic.blockAt(pos.x(), pos.y(), pos.z())));
            }
        }
        return List.copyOf(placed);
    }

    public record Placed(SchematicBlockEntity entity, String state) {

        public Placed {
            Objects.requireNonNull(entity, "entity");
            Objects.requireNonNull(state, "state");
        }
    }

    public record DesignDetails(List<Placed> blockEntities, List<SchematicEntity> entities, int dataVersion) {

        public DesignDetails {
            blockEntities = List.copyOf(blockEntities);
            entities = List.copyOf(entities);
        }

        public boolean isEmpty() {
            return blockEntities.isEmpty() && entities.isEmpty();
        }
    }
}
