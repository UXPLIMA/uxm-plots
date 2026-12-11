package com.uxplima.plots.adapter.inbound;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.world.DesignFiles;
import com.uxplima.plots.adapter.outbound.world.PlotSquaredTemplate;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.world.PlotTerrain;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.schematic.Schematic;
import com.uxplima.uxmlib.schematic.SchematicBiomes;
import com.uxplima.uxmlib.schematic.SchematicBlockEntity;
import com.uxplima.uxmlib.schematic.SchematicEntity;
import com.uxplima.uxmlib.schematic.Vec3i;
import com.uxplima.uxmlib.schematic.paper.CaptureOptions;
import com.uxplima.uxmlib.schematic.paper.SchematicCapture;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * What an operator does with designs: list them, save one from a plot they have decorated, and bring one
 * from a PlotSquared template.
 *
 * <p>Saving reads the plot the operator stands on and its share of the roads, half a road on every side, and
 * keeps only what differs from the plain world there. So a road decorated around one plot becomes every road,
 * an island built under one plot becomes an island under every plot, and the plot's own ground, if nobody
 * touched it, stays the layers'.
 *
 * <p>Every file is read and written off the server's threads, and the console gets the reason for anything
 * that fails; the operator gets a line that says it failed and where to look.
 */
@NullMarked
public final class DesignDesk {

    /** No capture is larger than this, which is a cell of 330 blocks the whole height of the world. */
    private static final long MOST = 48L * 1024 * 1024;

    private static final String VOID = "minecraft:structure_void";

    private final DesignFiles designs;
    private final Path designFolder;
    private final Path worldFolder;
    private final PlotWorlds worlds;
    private final Scheduler scheduler;
    private final Messages messages;
    private final SchematicCapture capture;
    private final Consumer<String> console;

    public DesignDesk(
            DesignFiles designs,
            Path designFolder,
            Path worldFolder,
            PlotWorlds worlds,
            Scheduler scheduler,
            Messages messages,
            SchematicCapture capture,
            Consumer<String> console) {
        this.designs = Objects.requireNonNull(designs, "designs");
        this.designFolder = Objects.requireNonNull(designFolder, "designFolder");
        this.worldFolder = Objects.requireNonNull(worldFolder, "worldFolder");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.capture = Objects.requireNonNull(capture, "capture");
        this.console = Objects.requireNonNull(console, "console");
    }

    /** Every design in the folder, and the worlds drawn with each. */
    public void list(CommandSender sender) {
        scheduler.async(() -> {
            List<String> names = designs.names();
            messages.send(sender, Keys.ADMIN_DESIGN_LIST_HEADER);
            if (names.isEmpty()) {
                messages.send(sender, Keys.ADMIN_DESIGN_LIST_NONE);
                return;
            }
            for (String name : names) {
                List<String> using = usersOf(name);
                if (using.isEmpty()) {
                    messages.send(sender, Keys.ADMIN_DESIGN_LIST_UNUSED, Text.placeholder("design", name));
                } else {
                    messages.send(
                            sender,
                            Keys.ADMIN_DESIGN_LIST_LINE,
                            Text.placeholder("design", name),
                            Text.placeholder("worlds", String.join(", ", using)));
                }
            }
        });
    }

    private List<String> usersOf(String name) {
        return worlds.all().stream()
                .filter(spec -> spec.design().name().equals(name))
                .map(PlotWorldSpec::world)
                .toList();
    }

    /** The template files in the folder, for a command's suggestions. */
    public List<String> templates() {
        if (!Files.isDirectory(designFolder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(designFolder)) {
            return files.map(path -> path.getFileName().toString())
                    .filter(file -> file.endsWith(".template") || file.endsWith(".zip"))
                    .sorted()
                    .toList();
        } catch (IOException unreadable) {
            return List.of();
        }
    }

    /**
     * Bring a PlotSquared template in as a design, and write a world file for it when there is none yet.
     *
     * @param file the template's file name in {@code designs/}
     * @param name what the design, and the world written for it, are called
     */
    public void importTemplate(CommandSender sender, String file, String name) {
        if (!DesignFiles.isName(name)) {
            messages.send(sender, Keys.ADMIN_DESIGN_BAD_NAME, Text.placeholder("input", name));
            return;
        }
        if (!usersOf(name).isEmpty()) {
            messages.send(sender, Keys.ADMIN_DESIGN_IN_USE, Text.placeholder("design", name));
            return;
        }
        Path template = designFolder.resolve(file).normalize();
        if (!designFolder.normalize().equals(template.getParent()) || !Files.isRegularFile(template)) {
            messages.send(sender, Keys.ADMIN_DESIGN_NO_FILE, Text.placeholder("file", file));
            return;
        }
        scheduler.async(() -> {
            PlotSquaredTemplate.Imported imported;
            try (InputStream in = Files.newInputStream(template)) {
                imported = PlotSquaredTemplate.read(in, DesignDesk::quarterTurn);
                designs.write(name, imported.design());
            } catch (IOException | RuntimeException failed) {
                console.accept("the template " + file + " could not be imported: " + failed.getMessage());
                messages.send(sender, Keys.ADMIN_DESIGN_IMPORT_FAILED, Text.placeholder("file", file));
                return;
            }
            PlotSquaredTemplate.Settings settings = imported.settings();
            Path world = worldFolder.resolve(name + ".conf");
            boolean written = !Files.exists(world) && writeWorld(world, name, settings);
            messages.send(
                    sender,
                    written ? Keys.ADMIN_DESIGN_IMPORTED : Keys.ADMIN_DESIGN_IMPORTED_KEPT,
                    Text.placeholder("design", name),
                    Text.placeholder("plot", String.valueOf(settings.plotSize())),
                    Text.placeholder("road", String.valueOf(settings.roadSize())),
                    Text.placeholder("file", "worlds/" + name + ".conf"));
        });
    }

    /**
     * Write the world file that draws a world with this design, named after it, so the next start creates it.
     *
     * <p>A design shipped with the plugin comes with the world it was drawn for: its ground, walls, road and
     * biome. Any other design gets the shipped world's file with the design's grid. Either way the grid is the
     * design's own, so the world cannot come up with roads drawn plain.
     *
     * <p>Refused when the file is there already, which is somebody's world, and when the server already has a
     * world by that name, which would turn a world that is not a plot world into one on the next start.
     */
    public void world(CommandSender sender, String design) {
        if (!DesignFiles.isName(design)) {
            messages.send(sender, Keys.ADMIN_DESIGN_BAD_NAME, Text.placeholder("input", design));
            return;
        }
        if (!Files.isRegularFile(designs.fileOf(design))) {
            messages.send(sender, Keys.ADMIN_DESIGN_NO_FILE, Text.placeholder("file", design + DesignFiles.SUFFIX));
            return;
        }
        Path file = worldFolder.resolve(design + ".conf");
        String shown = "worlds/" + design + ".conf";
        if (Files.exists(file)) {
            messages.send(sender, Keys.ADMIN_DESIGN_WORLD_EXISTS, Text.placeholder("file", shown));
            return;
        }
        if (Bukkit.getWorld(design) != null) {
            messages.send(sender, Keys.ADMIN_DESIGN_WORLD_TAKEN, Text.placeholder("world", design));
            return;
        }
        scheduler.async(() -> {
            DesignFiles.Grid grid;
            try {
                grid = designs.grid(design);
                Files.createDirectories(worldFolder);
                Files.writeString(
                        file,
                        worldFile(design, grid),
                        java.nio.charset.StandardCharsets.UTF_8,
                        java.nio.file.StandardOpenOption.CREATE_NEW);
            } catch (IOException | RuntimeException failed) {
                console.accept(
                        "the world file for the design " + design + " could not be written: " + failed.getMessage());
                messages.send(sender, Keys.ADMIN_DESIGN_WORLD_FAILED, Text.placeholder("design", design));
                return;
            }
            messages.send(
                    sender,
                    Keys.ADMIN_DESIGN_WORLD_WRITTEN,
                    Text.placeholder("file", shown),
                    Text.placeholder("design", design),
                    Text.placeholder("plot", String.valueOf(grid.plotSize())),
                    Text.placeholder("road", String.valueOf(grid.roadSize())));
        });
    }

    /**
     * The world file for a world named after a design and drawn with it.
     *
     * <p>The file shipped beside the design when there is one, else the shipped world's. The grid is written
     * from the design whichever it is, because a design of the same name the operator saved over a shipped one
     * may be for another grid.
     */
    static String worldFile(String design, DesignFiles.Grid grid) throws IOException {
        String text = shipped("/" + DesignFiles.FOLDER + "/" + design + ".conf");
        if (text == null) {
            text = shipped("/worlds/creative.conf");
        }
        if (text == null) {
            throw new IOException("the shipped world file is missing from the plugin");
        }
        text = text.replace("called \"creative\"", "called \"" + design + "\"");
        text = line(text, "create-world", "true");
        text = line(text, "plot-size", String.valueOf(grid.plotSize()));
        text = line(text, "road-size", String.valueOf(grid.roadSize()));
        return line(text, "design", quoted(design));
    }

    private static @org.jspecify.annotations.Nullable String shipped(String resource) throws IOException {
        try (InputStream in = DesignDesk.class.getResourceAsStream(resource)) {
            return in == null ? null : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    /** A block state turned a quarter turn the way PlotSquared turns its side road: east to north. */
    private static String quarterTurn(String state) {
        try {
            BlockData data = Bukkit.createBlockData(state);
            data.rotate(StructureRotation.COUNTERCLOCKWISE_90);
            return data.getAsString();
        } catch (IllegalArgumentException unknown) {
            return state;
        }
    }

    /**
     * A world file for an imported design: the shipped world's file, every comment and its order kept, with
     * the template's grid, ground, walls, road and biome, and the design.
     *
     * <p>Edited as text rather than loaded and saved, because a loader writes its keys back in its own order
     * and a file an operator reads top to bottom should read the way the shipped one does.
     */
    private boolean writeWorld(Path file, String name, PlotSquaredTemplate.Settings settings) {
        try (InputStream shipped = DesignDesk.class.getResourceAsStream("/worlds/creative.conf")) {
            if (shipped == null) {
                return false;
            }
            String text = new String(shipped.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            text = line(text, "create-world", "true");
            text = line(text, "plot-size", String.valueOf(settings.plotSize()));
            text = line(text, "road-size", String.valueOf(settings.roadSize()));
            text = line(text, "bottom-y", String.valueOf(settings.minGenHeight()));
            text = line(text, "  body", quoted(settings.wallFilling()));
            text = line(text, "  unclaimed-top", quoted(settings.wallBlock()));
            text = line(text, "  claimed-top", quoted(settings.wallClaimed()));
            text = line(text, "road-material", quoted(settings.roadBlock()));
            text = line(text, "biome", quoted(settings.biome()));
            text = line(text, "design", quoted(name));
            StringBuilder layers = new StringBuilder("layers = [\n");
            for (String layer : layers(settings)) {
                layers.append("  ").append(quoted(layer)).append('\n');
            }
            layers.append(']');
            text = java.util.regex.Pattern.compile("(?m)^layers = \\[[^\\]]*\\]")
                    .matcher(text)
                    .replaceFirst(java.util.regex.Matcher.quoteReplacement(layers.toString()));
            Files.writeString(file, text, java.nio.charset.StandardCharsets.UTF_8);
            return true;
        } catch (IOException unwritable) {
            console.accept(
                    "the world file for the design " + name + " could not be written: " + unwritable.getMessage());
            return false;
        }
    }

    /** The shipped file with one setting's value replaced, its spacing and its comment kept. */
    private static String line(String text, String key, String value) {
        return java.util.regex.Pattern.compile("(?m)^(" + java.util.regex.Pattern.quote(key) + "\\s*=\\s*).*$")
                .matcher(text)
                .replaceFirst("$1" + java.util.regex.Matcher.quoteReplacement(value));
    }

    private static String quoted(String value) {
        return "\"" + value.replace("\"", "") + "\"";
    }

    /** PlotSquared's ground as layers: bedrock when it has it, the filling, and the floor at the plot's height. */
    private static List<String> layers(PlotSquaredTemplate.Settings settings) {
        List<String> layers = new ArrayList<>();
        int bedrock = settings.bedrock() ? 1 : 0;
        if (bedrock == 1) {
            layers.add("bedrock 1");
        }
        int filling = settings.plotHeight() - settings.minGenHeight() - bedrock;
        if (filling > 0) {
            layers.add(settings.filling() + " " + filling);
        }
        layers.add(settings.floor() + " 1");
        return layers;
    }

    /**
     * Save the plot the operator stands on, with half a road on every side, as a design.
     *
     * <p>Refused under the name of a design a world is drawn with: that world's roads are in the ground, and a
     * new file under the old name would draw the next chunk differently from the last.
     */
    public void save(Player operator, String name) {
        if (!DesignFiles.isName(name)) {
            messages.send(operator, Keys.ADMIN_DESIGN_BAD_NAME, Text.placeholder("input", name));
            return;
        }
        if (!usersOf(name).isEmpty()) {
            messages.send(operator, Keys.ADMIN_DESIGN_IN_USE, Text.placeholder("design", name));
            return;
        }
        World world = operator.getWorld();
        Optional<PlotWorldSpec> found = worlds.find(world.getName());
        if (found.isEmpty()) {
            messages.send(operator, Keys.ADMIN_DESIGN_NOT_IN_A_PLOT_WORLD);
            return;
        }
        PlotWorldSpec spec = found.get();
        var grid = spec.grid();
        org.bukkit.Location standing = Objects.requireNonNull(operator.getLocation(), "where the operator stands");
        PlotCoordinates plot = grid.nearestPlot(standing.getBlockX(), standing.getBlockZ());
        PlotBounds bounds = grid.bounds(plot);
        int plotCorner = grid.roadSize() / 2;
        int cell = grid.cellSize();
        int minX = bounds.minX() - plotCorner;
        int minZ = bounds.minZ() - plotCorner;
        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight() - 1;
        long volume = (long) cell * cell * (maxY - minY + 1);
        if (volume > MOST) {
            messages.send(operator, Keys.ADMIN_DESIGN_TOO_LARGE);
            return;
        }
        messages.send(operator, Keys.ADMIN_DESIGN_SAVING, Text.placeholder("design", name));
        Vec3i corner = new Vec3i(minX, minY, minZ);
        capture.capture(
                        world,
                        corner,
                        new Vec3i(minX + cell - 1, maxY, minZ + cell - 1),
                        corner,
                        CaptureOptions.DEFAULT.withBiomes(true).withMaxVolume(MOST))
                .thenAcceptAsync(
                        captured -> finishSave(operator, name, spec, captured, minX, minY, minZ, plotCorner),
                        task -> scheduler.async(task))
                .exceptionally(failed -> {
                    console.accept("the design " + name + " could not be saved: " + failed.getMessage());
                    messages.send(operator, Keys.ADMIN_DESIGN_SAVE_FAILED, Text.placeholder("design", name));
                    return null;
                });
    }

    private void finishSave(
            Player operator,
            String name,
            PlotWorldSpec spec,
            Schematic captured,
            int minX,
            int minY,
            int minZ,
            int plotCorner) {
        Optional<Schematic> design = differences(spec, captured, minX, minY, minZ, plotCorner);
        if (design.isEmpty()) {
            messages.send(operator, Keys.ADMIN_DESIGN_NOTHING);
            return;
        }
        try {
            designs.write(name, design.get());
        } catch (IOException unwritable) {
            console.accept("the design " + name + " could not be written: " + unwritable.getMessage());
            messages.send(operator, Keys.ADMIN_DESIGN_SAVE_FAILED, Text.placeholder("design", name));
            return;
        }
        messages.send(
                operator,
                Keys.ADMIN_DESIGN_SAVED,
                Text.placeholder("design", name),
                Text.placeholder("plot", String.valueOf(spec.grid().plotSize())),
                Text.placeholder("road", String.valueOf(spec.grid().roadSize())));
    }

    /**
     * What a capture holds that the plain world does not, trimmed to the layers that hold anything.
     *
     * <p>The plain world is the world without any design, so a design saved over a world that already has
     * one keeps that one's blocks as well as the new ones. A plot edge matches either way its marker can be,
     * so a design saved over a claimed plot does not paint every plot claimed.
     */
    static Optional<Schematic> differences(
            PlotWorldSpec spec, Schematic captured, int minX, int minY, int minZ, int plotCorner) {
        PlotTerrain plain = new PlotTerrain(spec).plain();
        int cell = captured.width();
        Map<String, String> plainStates = new HashMap<>();
        String[] kept = new String[captured.width() * captured.height() * captured.length()];
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int y = 0; y < captured.height(); y++) {
            for (int z = 0; z < captured.length(); z++) {
                for (int x = 0; x < captured.width(); x++) {
                    String state = captured.blockAt(x, y, z);
                    int worldX = minX + x;
                    int worldY = minY + y;
                    int worldZ = minZ + z;
                    String unclaimed = plainState(plain, worldX, worldY, worldZ, false, plainStates);
                    String claimed = plainState(plain, worldX, worldY, worldZ, true, plainStates);
                    if (state.equals(unclaimed) || state.equals(claimed)) {
                        continue;
                    }
                    kept[captured.indexOf(x, y, z)] = state;
                    lowest = Math.min(lowest, y);
                    highest = Math.max(highest, y);
                }
            }
        }
        if (lowest == Integer.MAX_VALUE) {
            return Optional.empty();
        }
        int height = highest - lowest + 1;
        Schematic.Builder builder = Schematic.builder(cell, height, cell).dataVersion(captured.dataVersion());
        for (int y = 0; y < height; y++) {
            for (int z = 0; z < cell; z++) {
                for (int x = 0; x < cell; x++) {
                    String state = kept[captured.indexOf(x, lowest + y, z)];
                    builder.block(x, y, z, state == null ? VOID : state);
                }
            }
        }
        for (SchematicBlockEntity entity : captured.blockEntities()) {
            Vec3i pos = entity.pos();
            if (pos.y() >= lowest && pos.y() <= highest && kept[captured.indexOf(pos.x(), pos.y(), pos.z())] != null) {
                builder.blockEntity(new SchematicBlockEntity(
                        new Vec3i(pos.x(), pos.y() - lowest, pos.z()), entity.id(), entity.data()));
            }
        }
        for (SchematicEntity entity : captured.entities()) {
            if (entity.y() >= lowest && entity.y() < highest + 1) {
                builder.entity(
                        new SchematicEntity(entity.x(), entity.y() - lowest, entity.z(), entity.id(), entity.data()));
            }
        }
        int groundLayer = plain.groundY() - minY;
        captured.biomes()
                .flatMap(biomes -> columnBiomes(spec, captured, biomes, groundLayer))
                .ifPresent(builder::biomes);
        int ground = plain.groundY() - (minY + lowest);
        builder.metadata(
                DesignFiles.metadata(spec.grid().plotSize(), spec.grid().roadSize(), plotCorner, plotCorner, ground));
        return Optional.of(builder.build());
    }

    private static String plainState(
            PlotTerrain plain, int x, int y, int z, boolean claimed, Map<String, String> known) {
        Optional<String> name = plain.materialAt(x, y, z, claimed);
        if (name.isEmpty()) {
            return "minecraft:air";
        }
        return known.computeIfAbsent(name.get(), DesignDesk::asState);
    }

    /** A material name as the block state the generator writes for it. */
    private static String asState(String name) {
        Material material = Material.matchMaterial(name);
        if (material != null && material.isBlock()) {
            return material.createBlockData().getAsString();
        }
        try {
            return Bukkit.createBlockData(name).getAsString();
        } catch (IllegalArgumentException unknown) {
            return name;
        }
    }

    /** The biomes of the capture, one a column at the ground, when any column's is not the world's. */
    private static Optional<SchematicBiomes> columnBiomes(
            PlotWorldSpec spec, Schematic captured, SchematicBiomes biomes, int groundLayer) {
        String plain = biomeKey(spec.biome());
        List<String> palette = biomes.palette();
        boolean differs = false;
        int cell = captured.width();
        int[] chosen = new int[cell * cell];
        int ground = Math.max(0, Math.min(captured.height() - 1, groundLayer));
        for (int z = 0; z < cell; z++) {
            for (int x = 0; x < cell; x++) {
                int index = biomes.indexAt(captured.indexOf(x, ground, z), cell, cell);
                chosen[x + z * cell] = index;
                if (index >= 0
                        && index < palette.size()
                        && !biomeKey(palette.get(index)).equals(plain)) {
                    differs = true;
                }
            }
        }
        if (!differs) {
            return Optional.empty();
        }
        com.uxplima.uxmlib.schematic.PaletteIndices indices =
                com.uxplima.uxmlib.schematic.PaletteIndices.of(cell * cell);
        for (int column = 0; column < chosen.length; column++) {
            indices.set(column, Math.max(0, chosen[column]));
        }
        return Optional.of(SchematicBiomes.perColumn(palette, indices));
    }

    private static String biomeKey(String biome) {
        String key = biome.trim().toLowerCase(java.util.Locale.ROOT);
        return key.contains(":") ? key : "minecraft:" + key;
    }

    /** Suggestions for a design name: the designs there are. */
    public List<String> names() {
        return designs.names();
    }
}
