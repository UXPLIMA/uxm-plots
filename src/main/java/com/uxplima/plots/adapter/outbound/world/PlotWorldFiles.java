package com.uxplima.plots.adapter.outbound.world;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.world.EntityLimits;
import com.uxplima.plots.domain.world.PlotPrice;
import com.uxplima.plots.domain.world.PlotWalls;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.WorldLayer;
import com.uxplima.plots.domain.world.WorldLayers;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Reads the {@code worlds/} folder: one file per plot world, named after the world.
 *
 * <p>One file per world is what lets a server run a beginners' world of small plots beside a builders' world
 * of large ones, and what keeps the two from sharing a single block of configuration they both have to
 * agree on. The file name is the world name, so nothing inside the file repeats it and nothing can disagree
 * with it.
 *
 * <p>Nothing here throws at a caller. A file that is missing, unreadable or half wrong costs that one world,
 * and the reason goes to the console with the file name and the line that is wrong. A server has to start
 * when one world file is broken, because the alternative is a server that will not start on the morning an
 * operator edits one.
 *
 * <p>The snapshot is swapped in as one immutable map, so a reload is never half applied and a reader on a
 * region thread never sees a world that is being rebuilt.
 */
public final class PlotWorldFiles implements PlotWorlds {

    private static final String SUFFIX = ".conf";

    /** What a layer line looks like: a material, a space, and how many blocks deep it is. */
    private static final int LAYER_PARTS = 2;

    /** How a layer line is cut. Any run of spaces, so an operator may line the file up. */
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final Path folder;
    private final Consumer<String> problems;

    /**
     * The map and the order, held together so a reader cannot see one half of a reload.
     *
     * <p>The order is kept apart rather than read off the map, because {@code Map.copyOf} makes no promise
     * about the order it hands its entries back in: the immutable map salts its layout per run, so a menu
     * built from it would list the worlds one way today and another way after a restart.
     */
    private record Snapshot(Map<String, PlotWorldSpec> byName, List<PlotWorldSpec> inOrder) {}

    private volatile Snapshot snapshot = new Snapshot(Map.of(), List.of());

    public PlotWorldFiles(Path folder, Consumer<String> problems) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.problems = Objects.requireNonNull(problems, "problems");
        reload();
    }

    /** Read the folder again. Called at boot and on every reload, and it replaces the whole snapshot. */
    public void reload() {
        Map<String, PlotWorldSpec> found = new LinkedHashMap<>();
        if (!Files.isDirectory(folder)) {
            snapshot = new Snapshot(Map.of(), List.of());
            return;
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(path -> path.toString().endsWith(SUFFIX))
                    .sorted()
                    .toList()) {
                readOne(file).ifPresent(world -> found.put(world.world(), world));
            }
        } catch (IOException unreadable) {
            problems.accept("the worlds folder at " + folder + " could not be listed: " + unreadable.getMessage());
        }
        snapshot = new Snapshot(Map.copyOf(found), List.copyOf(found.values()));
    }

    @Override
    public Optional<PlotWorldSpec> find(String world) {
        Objects.requireNonNull(world, "world");
        return Optional.ofNullable(snapshot.byName().get(world));
    }

    @Override
    public List<PlotWorldSpec> all() {
        return snapshot.inOrder();
    }

    /** How many worlds were read, which is what the doctor reports. */
    public int count() {
        return snapshot.inOrder().size();
    }

    private Optional<PlotWorldSpec> readOne(Path file) {
        String fileName = file.getFileName().toString();
        String world = fileName.substring(0, fileName.length() - SUFFIX.length());
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            return Optional.of(new PlotWorldSpec(
                    world,
                    grid(root),
                    layers(root),
                    walls(root.node("walls")),
                    root.node("road-material").getString("SMOOTH_STONE_SLAB"),
                    root.node("biome").getString("PLAINS"),
                    root.node("max-plots-per-player").getInt(0),
                    flagDefaults(root),
                    lockedFlags(root),
                    entities(root),
                    price(root),
                    root.node("starter-template").getString("")));
        } catch (IOException unreadable) {
            problems.accept(fileName + " could not be read: " + unreadable.getMessage());
        } catch (IllegalArgumentException wrong) {
            problems.accept(fileName + " describes no world we can generate: " + wrong.getMessage());
        }
        return Optional.empty();
    }

    /**
     * What a plot costs here, and what a refund gives back.
     *
     * <p>A file with no price block is a free world, which is what every world was before this and what
     * most creative servers want. A curve this release does not know reads as flat rather than stopping the
     * world from loading: one word in one file must never cost an operator their world.
     */
    private PlotPrice price(ConfigurationNode root) {
        ConfigurationNode written = root.node("price");
        if (written.virtual()) {
            return PlotPrice.FREE;
        }
        String shape = written.node("curve").getString("flat");
        PlotPrice.Curve curve = PlotPrice.Curve.parse(shape).orElseGet(() -> {
            problems.accept("the price curve '" + shape + "' is not one this release knows, so it is flat");
            return PlotPrice.Curve.FLAT;
        });
        return new PlotPrice(
                BigDecimal.valueOf(written.node("first").getDouble(0.0d)),
                BigDecimal.valueOf(written.node("step").getDouble(0.0d)),
                curve,
                CurrencyId.parse(written.node("currency").getString("")).orElse(null),
                BigDecimal.valueOf(written.node("refund-share").getDouble(0.0d)));
    }

    private static PlotGrid grid(ConfigurationNode root) {
        return new PlotGrid(
                root.node("plot-size").getInt(64),
                root.node("road-size").getInt(7),
                root.node("origin", "x").getInt(0),
                root.node("origin", "z").getInt(0));
    }

    private static WorldLayers layers(ConfigurationNode root) {
        List<WorldLayer> bands = new ArrayList<>();
        for (ConfigurationNode line : root.node("layers").childrenList()) {
            bands.add(layer(line.getString("")));
        }
        if (bands.isEmpty()) {
            bands = List.of(new WorldLayer("BEDROCK", 1), new WorldLayer("DIRT", 2), new WorldLayer("GRASS_BLOCK", 1));
        }
        return new WorldLayers(root.node("bottom-y").getInt(-64), bands);
    }

    /**
     * One layer line: {@code "dirt 2"}.
     *
     * <p>A material and a count rather than a block of two keys, because an operator reads the ground as a
     * list from the bottom up and a list of four words is the shape that reads like one.
     */
    private static WorldLayer layer(String line) {
        // Splitter rather than String.split, which drops a trailing empty field and would read "dirt 2 "
        // as a well formed line by accident.
        List<String> parts = List.of(WHITESPACE.split(line.trim(), -1));
        if (parts.size() != LAYER_PARTS) {
            throw new IllegalArgumentException(
                    "a layer is written as a material and a depth, such as \"dirt 2\", and this reads \"" + line
                            + "\"");
        }
        try {
            return new WorldLayer(parts.get(0), Integer.parseInt(parts.get(1)));
        } catch (NumberFormatException notANumber) {
            throw new IllegalArgumentException("the depth of the layer \"" + line + "\" is not a number");
        }
    }

    /**
     * The flags this world disagrees with, which is all a world file needs to write.
     *
     * <p>A name that is not a flag costs that line and a console note rather than the whole world: an
     * operator who mistypes one flag should not lose the world it was in.
     */
    private Map<PlotFlag, Boolean> flagDefaults(ConfigurationNode root) {
        Map<PlotFlag, Boolean> defaults = new LinkedHashMap<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> written :
                root.node("flags").childrenMap().entrySet()) {
            String name = String.valueOf(written.getKey());
            PlotFlag.parse(name)
                    .ifPresentOrElse(
                            flag -> defaults.put(flag, written.getValue().getBoolean(flag.shippedDefault())),
                            () -> problems.accept("there is no flag called \"" + name + "\""));
        }
        return defaults;
    }

    /**
     * How many entities one plot here may hold.
     *
     * <p>A world that names nothing gets no limit. That is the right default for an upgrade: a server that
     * has been running without caps does not suddenly start killing what players built.
     */
    private static EntityLimits entities(ConfigurationNode root) {
        ConfigurationNode node = root.node("entities");
        Map<String, Integer> perType = new LinkedHashMap<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> named :
                node.node("per-type").childrenMap().entrySet()) {
            perType.put(String.valueOf(named.getKey()), named.getValue().getInt(0));
        }
        return new EntityLimits(
                node.node("default").getInt(0), node.node("total").getInt(0), perType);
    }

    /** The flags a plot in this world may not change. */
    private Set<PlotFlag> lockedFlags(ConfigurationNode root) {
        Set<PlotFlag> locked = new LinkedHashSet<>();
        for (ConfigurationNode written : root.node("locked-flags").childrenList()) {
            String name = written.getString("");
            PlotFlag.parse(name)
                    .ifPresentOrElse(locked::add, () -> problems.accept("there is no flag called \"" + name + "\""));
        }
        return locked;
    }

    private static PlotWalls walls(ConfigurationNode node) {
        return new PlotWalls(
                node.node("body").getString("SMOOTH_STONE"),
                node.node("unclaimed-top").getString("STONE_SLAB"),
                node.node("claimed-top").getString("BRICK_SLAB"));
    }
}
