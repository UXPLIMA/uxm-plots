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

public final class PlotWorldFiles implements PlotWorlds {

    private static final String SUFFIX = ".conf";

    private final Path folder;
    private final Consumer<String> problems;

    private record Snapshot(Map<String, PlotWorldSpec> byName, List<PlotWorldSpec> inOrder, List<String> refused) {}

    private volatile Snapshot snapshot = new Snapshot(Map.of(), List.of(), List.of());

    @FunctionalInterface
    public interface Settling {

        PlotWorldSpec settle(PlotWorldSpec fromFile);

        static Settling asWritten() {
            return fromFile -> fromFile;
        }
    }

    private final Settling settling;

    @FunctionalInterface
    public interface Designs {

        WorldDesign read(String name);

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

    public int count() {
        return snapshot.inOrder().size();
    }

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
                    root.node("guard-edits").getBoolean(true),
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

    private static List<String> lines(ConfigurationNode node) {
        List<String> written = new ArrayList<>();
        for (ConfigurationNode line : node.childrenList()) {
            written.add(line.getString(""));
        }
        return List.copyOf(written);
    }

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
