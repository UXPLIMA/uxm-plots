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

/**
 * The designs in the plugin's {@code designs/} folder, one Sponge schematic each.
 *
 * <p>A design file is an ordinary {@code .schem} that WorldEdit, FastAsyncWorldEdit and every structure tool
 * can open. What makes it a design is a compound of its own under the schematic's metadata, which says the
 * grid it was made for and where in it the plot sits; uxmPlots writes it when it saves or imports a design,
 * and a file without it is refused by name rather than laid over a world at a guess.
 *
 * <p>A structure void in the file is a position the design leaves to the plain world, as it is for a
 * structure block. Everything else, air included, is the design's.
 *
 * <p>Block states written by an older game are read as the game reads them now, so a design saved on 1.19
 * still has its grass. A block the server cannot read at all refuses the design, naming the block.
 */
@NullMarked
public final class DesignFiles {

    /** The folder, under the plugin's data folder. */
    public static final String FOLDER = "designs";

    /** What a design file ends with. */
    public static final String SUFFIX = ".schem";

    /** The metadata compound that makes a schematic a design. */
    static final String META = "UxmPlots";

    static final String STRUCTURE_VOID = "minecraft:structure_void";

    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,32}");

    private final Path folder;
    private final BlockStates states;
    private final Map<String, Loaded> cache = new ConcurrentHashMap<>();

    /** A design read from its file, with what the generator cannot write: block entities and entities. */
    public record Loaded(WorldDesign design, DesignDetails details, long modified) {}

    public DesignFiles(Path folder) {
        this(folder, new BlockStates());
    }

    DesignFiles(Path folder, BlockStates states) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.states = Objects.requireNonNull(states, "states");
    }

    /** Whether a name can be a design's: lower case letters, digits, dashes and underscores, up to 32. */
    public static boolean isName(String name) {
        return NAME.matcher(name).matches();
    }

    /** Where a design's file is, or would be. */
    public Path fileOf(String name) {
        if (!isName(name)) {
            throw new IllegalArgumentException(
                    "'" + name + "' is not a design name: use lower case letters, digits, - and _, up to 32");
        }
        return folder.resolve(name + SUFFIX);
    }

    /** The names of every design in the folder, sorted. */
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

    /**
     * Read a design, or hand back the copy already read when its file has not changed since.
     *
     * @throws IllegalArgumentException when there is no such design or it cannot be laid over a world, saying
     *     why
     */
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

    /** The plot and road a design is made for. */
    public record Grid(int plotSize, int roadSize) {}

    /**
     * The plot and road a design is made for, read from its note without reading its blocks, so it needs no
     * server.
     *
     * @throws IllegalArgumentException when there is no such design or its file is not a design, saying why
     */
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

    /** The details of a design already read, for laying its block entities and entities into a world. */
    public Optional<DesignDetails> details(String name) {
        return Optional.ofNullable(cache.get(name)).map(Loaded::details);
    }

    /**
     * Write a design's file, replacing any file of that name in one step.
     *
     * <p>Written beside the old file and moved over it, so a server stopped halfway through leaves the old
     * design whole rather than half of the new one.
     */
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

    /** The metadata that makes a schematic a design for this grid, with the plot at this corner. */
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

    /**
     * The biome each column of a design is given, read at the design's ground.
     *
     * <p>A design is laid column by column, and a biome that changed with height would be a biome the player
     * standing on the road sees one way and the fish in the river another. So one biome a column, read at the
     * layer a player stands on. Only a column whose biome the file names is given one; the plain world's
     * stands elsewhere.
     */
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

    /**
     * Every block entity in a design with the block it stands in, as the file wrote both.
     *
     * <p>As the file wrote them rather than as the server reads them now: a sign's text changed shape when
     * signs got two sides, and the block and its text are read together, against the game the file came from.
     */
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

    /** A block entity of a design and the block state it belongs in. */
    public record Placed(SchematicBlockEntity entity, String state) {

        public Placed {
            Objects.requireNonNull(entity, "entity");
            Objects.requireNonNull(state, "state");
        }
    }

    /**
     * The parts of a design the generator cannot write, in the design's own coordinates: what a sign says,
     * what a chest holds, what a banner shows, and the entities standing in it.
     *
     * @param dataVersion the game the file was written by, which is how its block entities are read
     */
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
