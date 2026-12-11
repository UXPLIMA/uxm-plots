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
import java.util.stream.Stream;

import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.world.BiomeChoice;
import com.uxplima.plots.domain.world.BlockPattern;
import com.uxplima.plots.domain.world.EntityLimits;
import com.uxplima.plots.domain.world.ForcedGameMode;
import com.uxplima.plots.domain.world.PlotPrice;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.PregenPlan;
import com.uxplima.plots.domain.world.Surface;
import com.uxplima.plots.domain.world.WorldDesign;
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

    private final Path folder;
    private final Consumer<String> problems;

    /**
     * The map and the order, held together so a reader cannot see one half of a reload.
     *
     * <p>The order is kept apart rather than read off the map, because {@code Map.copyOf} makes no promise
     * about the order it hands its entries back in: the immutable map salts its layout per run, so a menu
     * built from it would list the worlds one way today and another way after a restart.
     */
    private record Snapshot(Map<String, PlotWorldSpec> byName, List<PlotWorldSpec> inOrder, List<String> refused) {}

    private volatile Snapshot snapshot = new Snapshot(Map.of(), List.of(), List.of());

    /**
     * What decides the shape a world actually runs on.
     *
     * <p>The file says what an operator wants and the ground says what they have. A world that is already
     * generated keeps the shape it was generated with, whatever the file has since been edited to say, and
     * this is the seam that enforces it. It is a seam rather than a call because this class is built before
     * anything else and has no business knowing where the server keeps its worlds.
     */
    @FunctionalInterface
    public interface Settling {

        /** The spec this world runs on, given the one its file describes. */
        PlotWorldSpec settle(PlotWorldSpec fromFile);

        /** For a test, and for a plugin that has not been told where the worlds are yet. */
        static Settling asWritten() {
            return fromFile -> fromFile;
        }
    }

    private final Settling settling;

    /**
     * Where a world's design is read from.
     *
     * <p>A seam for the same reason as {@link Settling}: reading a design means reading block states, which
     * needs the server, and this class is built and tested without one.
     */
    @FunctionalInterface
    public interface Designs {

        /**
         * The design by this name, read.
         *
         * @throws IllegalArgumentException when it cannot be read or used, saying why
         */
        WorldDesign read(String name);

        /** For a test, and for a plugin with no designs folder: every design is missing. */
        static Designs none() {
            return name -> {
                throw new IllegalArgumentException("there is no design called " + name);
            };
        }
    }

    private final Designs designs;

    public PlotWorldFiles(Path folder, Consumer<String> problems) {
        this(folder, problems, Settling.asWritten());
    }

    public PlotWorldFiles(Path folder, Consumer<String> problems, Settling settling) {
        this(folder, problems, settling, Designs.none());
    }

    public PlotWorldFiles(Path folder, Consumer<String> problems, Settling settling, Designs designs) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.problems = Objects.requireNonNull(problems, "problems");
        this.settling = Objects.requireNonNull(settling, "settling");
        this.designs = Objects.requireNonNull(designs, "designs");
        reload();
    }

    /** Read the folder again. Called at boot and on every reload, and it replaces the whole snapshot. */
    public void reload() {
        Map<String, PlotWorldSpec> found = new LinkedHashMap<>();
        List<String> refused = new ArrayList<>();
        if (!Files.isDirectory(folder)) {
            snapshot = new Snapshot(Map.of(), List.of(), List.of());
            return;
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(path -> path.toString().endsWith(SUFFIX))
                    .sorted()
                    .toList()) {
                readOne(file).ifPresent(fromFile -> {
                    // The ground has the last word. A world whose file asks for a shape it cannot have runs
                    // on the shape it was generated with, and is named here so the doctor can say so.
                    PlotWorldSpec running = settling.settle(fromFile);
                    if (!running.shape().equals(fromFile.shape())) {
                        refused.add(running.world());
                    }
                    found.put(running.world(), designed(running));
                });
            }
        } catch (IOException unreadable) {
            problems.accept("the worlds folder at " + folder + " could not be listed: " + unreadable.getMessage());
        }
        snapshot = new Snapshot(Map.copyOf(found), List.copyOf(found.values()), List.copyOf(refused));
    }

    /**
     * The world with its design read, or drawn plain when the design cannot be.
     *
     * <p>Drawn plain rather than refused. A world that is not a plot world is a world with no protection at
     * all, and a missing file is not worth that. The line says so, and the roads generated from then on are
     * plain until the file is back.
     */
    private PlotWorldSpec designed(PlotWorldSpec spec) {
        String name = spec.design().name();
        if (name.isEmpty()) {
            return spec;
        }
        try {
            WorldDesign design = designs.read(name);
            if (!design.fits(spec.grid().plotSize(), spec.grid().roadSize())) {
                problems.accept("the world " + spec.world() + " has plots of "
                        + spec.grid().plotSize() + " and roads of "
                        + spec.grid().roadSize() + ", and the design " + name + " is for plots of " + design.plotSize()
                        + " and roads of " + design.roadSize() + ", so its roads are drawn plain");
                return spec;
            }
            return spec.withDesign(design);
        } catch (IllegalArgumentException unusable) {
            problems.accept("the world " + spec.world() + " cannot use its design: " + unusable.getMessage()
                    + ". Its roads are drawn plain until the design is fixed.");
            return spec;
        }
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

    /**
     * Every world whose file asks for a shape it cannot have, which is what the doctor reports.
     *
     * <p>A console line at boot is read by whoever was watching the console at boot. This is the same fact
     * asked for on purpose, which is how an operator who inherited the server finds out why their plot size
     * is not the plot size they wrote.
     */
    public List<String> refusedShapes() {
        return snapshot.refused();
    }

    private Optional<PlotWorldSpec> readOne(Path file) {
        String fileName = file.getFileName().toString();
        String world = fileName.substring(0, fileName.length() - SUFFIX.length());
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            PlotWorldSpec.Shape shape = ShapeCodec.read(root);
            return Optional.of(new PlotWorldSpec(
                    world,
                    shape.grid(),
                    shape.layers(),
                    shape.walls(),
                    shape.roadMaterial(),
                    shape.biome(),
                    root.node("max-plots-per-player").getInt(0),
                    flagDefaults(root),
                    lockedFlags(root),
                    entities(root),
                    price(root),
                    root.node("starter-template").getString(""),
                    gameMode(root, fileName),
                    pregen(root, fileName),
                    // On unless the operator says otherwise. A world that generates its own plots and
                    // then lets one command write over all of them is a world whose protection is
                    // decoration, and an operator who wants that has to say so.
                    root.node("guard-edits").getBoolean(true),
                    // Off unless the operator says otherwise: the wall is what the world drew between
                    // two builds, and an owner who wants to join theirs to the road is the exception.
                    root.node("walls-editable").getBoolean(false),
                    visitPolicy(root, fileName),
                    patterns(root, fileName),
                    biomes(root, fileName),
                    root.node("create-world").getBoolean(false),
                    WorldDesign.named(shape.design())));
        } catch (IOException unreadable) {
            problems.accept(fileName + " could not be read: " + unreadable.getMessage());
        } catch (IllegalArgumentException wrong) {
            problems.accept(fileName + " describes no world we can generate: " + wrong.getMessage());
        }
        return Optional.empty();
    }

    /**
     * The biomes this world offers, in the order the operator wrote them.
     *
     * <p>A catalogue and not a free field. Every biome the server has is one somebody would type, and most
     * of them have no business on a creative plot. An entry naming no biome is dropped with a line rather
     * than stopping the world from loading.
     */
    private List<BiomeChoice> biomes(ConfigurationNode root, String fileName) {
        List<BiomeChoice> offered = new ArrayList<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> named :
                root.node("biomes").childrenMap().entrySet()) {
            String biome = named.getValue().node("biome").getString("");
            if (biome.isBlank()) {
                problems.accept(fileName + " offers a biome called '" + named.getKey() + "' that names no biome");
                continue;
            }
            offered.add(new BiomeChoice(
                    String.valueOf(named.getKey()),
                    biome,
                    named.getValue().node("permission").getString("")));
        }
        return offered;
    }

    /**
     * The patterns this world offers for each face of a plot, in the order the operator wrote them.
     *
     * <p>One block rather than three, and one loop rather than three, because a floor, a wall and a border
     * differ only in which shape they are laid over. Three readers would be three chances to read the gate
     * differently, and the one that was wrong would be whichever face an operator happened not to sell.
     *
     * <p>A world with no block offers nothing, which is every world until an operator writes a catalogue.
     * An entry naming no material is dropped with a line rather than stopping the world from loading: one
     * bad pattern must never cost an operator their world.
     */
    private Map<Surface, List<BlockPattern>> patterns(ConfigurationNode root, String fileName) {
        Map<Surface, List<BlockPattern>> offered = new LinkedHashMap<>();
        for (Surface surface : Surface.values()) {
            List<BlockPattern> forFace = new ArrayList<>();
            for (Map.Entry<Object, ? extends ConfigurationNode> named :
                    root.node("patterns", surface.id()).childrenMap().entrySet()) {
                ConfigurationNode written = named.getValue();
                List<BlockPattern.Weighted> parts = new ArrayList<>();
                for (ConfigurationNode part : written.node("materials").childrenList()) {
                    String material = part.node("material").getString("");
                    if (!material.isBlank() && org.bukkit.Material.matchMaterial(material) == null) {
                        // Said here and left out. A name the server does not know used to be written as air
                        // across a whole layer, and a floor with a typo in it took a build's floor away.
                        problems.accept(fileName + " names '" + material + "' in the " + surface.id() + " called '"
                                + named.getKey() + "', and this server has no such block, so that part is left out");
                        continue;
                    }
                    if (!material.isBlank()) {
                        parts.add(new BlockPattern.Weighted(
                                material, Math.max(1, part.node("weight").getInt(1))));
                    }
                }
                if (parts.isEmpty()) {
                    problems.accept(fileName + " offers a " + surface.id() + " called '" + named.getKey()
                            + "' that names no material");
                    continue;
                }
                forFace.add(new BlockPattern(
                        String.valueOf(named.getKey()),
                        parts,
                        Math.max(1, written.node("tile").getInt(1)),
                        written.node("permission").getString("")));
            }
            offered.put(surface, List.copyOf(forFace));
        }
        return offered;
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
        BigDecimal first = BigDecimal.valueOf(written.node("first").getDouble(0.0d));
        BigDecimal step = BigDecimal.valueOf(written.node("step").getDouble(0.0d));
        // Flat rather than the shape they wrote, and the whole price rather than nothing, because the
        // safe direction here is charging. A geometric step under one makes every plot after the first
        // cheaper than it, and a step of zero makes the whole world free after one claim. The shipped
        // file writes step = 0.0 beside a flat curve, so the word on its own is one edit away.
        if (first.signum() > 0 && curve.fallsWith(step)) {
            problems.accept("a geometric price stepped by " + step + " would make every plot after the"
                    + " first cheaper than it, so the price is flat until the step is at least 1");
            curve = PlotPrice.Curve.FLAT;
        }
        return new PlotPrice(
                first,
                step,
                curve,
                CurrencyId.parse(written.node("currency").getString("")).orElse(null),
                BigDecimal.valueOf(written.node("refund-share").getDouble(0.0d)));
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

    /**
     * The gate a plot here starts with.
     *
     * <p>Open until this world says otherwise, which is what a creative world wants and what a staff
     * world does not. A word we do not know costs the setting and not the world: the file is otherwise
     * fine, and refusing to generate a world over one misspelling would take a server's plots away.
     */
    private VisitPolicy visitPolicy(ConfigurationNode root, String fileName) {
        String named = root.node("visit-policy").getString("");
        if (named.isBlank()) {
            return VisitPolicy.OPEN;
        }
        return VisitPolicy.parse(named).orElseGet(() -> {
            problems.accept(fileName + " starts its plots as '" + named + "', which is not one of "
                    + java.util.Arrays.toString(VisitPolicy.values()) + ", so they start open");
            return VisitPolicy.OPEN;
        });
    }

    /**
     * What this world does to the game mode of whoever walks into it.
     *
     * <p>A world with no block leaves everybody alone, which is every world until an operator writes one.
     * A mode this release does not know costs the line and not the world: a typo in one word must never be
     * a world that will not load.
     */
    private ForcedGameMode gameMode(ConfigurationNode root, String fileName) {
        ConfigurationNode written = root.node("game-mode");
        if (written.virtual()) {
            return ForcedGameMode.NONE;
        }
        String named = written.node("mode").getString("");
        ForcedGameMode.Mode mode = ForcedGameMode.Mode.parse(named).orElseGet(() -> {
            problems.accept(fileName + " puts everybody into '" + named + "', which is not a game mode, so it"
                    + " leaves them as they are");
            return ForcedGameMode.Mode.NONE;
        });
        return new ForcedGameMode(mode, lines(written.node("on-entering")), lines(written.node("on-leaving")));
    }

    /**
     * Whether this world generates ahead of its players.
     *
     * <p>A world with no block generates nothing ahead, which is every world until an operator writes one.
     * A floor written below what the plan will hold is clamped and said out loud, because a floor of zero
     * is the fast mode this plugin does not ship, written another way.
     */
    private PregenPlan pregen(ConfigurationNode root, String fileName) {
        ConfigurationNode written = root.node("pre-generation");
        if (written.virtual()) {
            return PregenPlan.OFF;
        }
        double asked = written.node("tps-floor").getDouble(PregenPlan.LOWEST_FLOOR);
        PregenPlan plan = new PregenPlan(
                Math.max(0, written.node("radius-chunks").getInt(0)),
                written.node("chunks-per-batch").getInt(4),
                asked);
        if (plan.runs() && plan.tpsFloor() > asked) {
            problems.accept(fileName + " asks to keep generating down to " + asked + " ticks per second,"
                    + " which is a server nobody is playing on. It stops at " + plan.tpsFloor()
                    + " instead. Widen chunks-per-batch to generate faster: that costs time, not data.");
        }
        return plan;
    }

    /** One effect list, in the order the operator wrote it. */
    private static List<String> lines(ConfigurationNode node) {
        List<String> written = new ArrayList<>();
        for (ConfigurationNode line : node.childrenList()) {
            written.add(line.getString(""));
        }
        return List.copyOf(written);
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
}
