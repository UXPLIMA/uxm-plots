package com.uxplima.plots.adapter.outbound;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import com.uxplima.plots.domain.level.LevelCurve;
import com.uxplima.plots.domain.level.LevelWeights;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Reads {@code levels.conf}: what raises a plot's level, and what a level is worth.
 *
 * <p>Its own file rather than a block of {@code config.conf}, because it is a ladder an operator tunes
 * while watching their server and everything in the main file is a switch they set once. A file somebody
 * edits weekly should not sit in the middle of one they edit twice.
 *
 * <p>A file that is missing or half wrong costs the tuning and not the server: the shipped curve and the
 * shipped weights answer instead, and the reason goes to the console.
 */
@NullMarked
public final class LevelFile {

    /** Where the file lives, beside the configuration. */
    public static final String FILE = "levels.conf";

    /** The three halves, held together so a reader never sees part of a reload. */
    private record Snapshot(
            LevelCurve curve,
            LevelWeights weights,
            Map<Integer, Integer> extraPlots,
            Map<Integer, Integer> extraMerges,
            Map<Integer, java.util.List<String>> catalogue,
            Map<Integer, java.util.List<String>> flags) {}

    private final Path file;
    private final Consumer<String> problems;

    private volatile Snapshot snapshot =
            new Snapshot(LevelCurve.DEFAULT, LevelWeights.DEFAULT, Map.of(), Map.of(), Map.of(), Map.of());

    public LevelFile(Path file, Consumer<String> problems) {
        this.file = Objects.requireNonNull(file, "file");
        this.problems = Objects.requireNonNull(problems, "problems");
        reload();
    }

    /** Read the file again, and replace the whole snapshot. */
    public void reload() {
        if (!Files.isRegularFile(file)) {
            problems.accept("there is no level file at " + file + ", so the shipped ladder is used");
            snapshot = new Snapshot(LevelCurve.DEFAULT, LevelWeights.DEFAULT, Map.of(), Map.of(), Map.of(), Map.of());
            return;
        }
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            snapshot = new Snapshot(
                    curve(root),
                    weights(root),
                    unlocks(root, "extra-plots"),
                    unlocks(root, "extra-merges"),
                    granted(root, "catalogue"),
                    granted(root, "flags"));
        } catch (IOException unreadable) {
            problems.accept("the level file could not be read: " + unreadable.getMessage());
        }
    }

    public LevelCurve curve() {
        return snapshot.curve();
    }

    public LevelWeights weights() {
        return snapshot.weights();
    }

    /**
     * How many extra plots a level unlocks, counting every unlock at or below it.
     *
     * <p>Added up rather than replaced, so a plot at level six holding a level three unlock has both. An
     * operator who wants them to replace each other writes the total at each level, which is what the
     * shipped file does not do on purpose: adding is the one an operator can reason about.
     */
    public int extraPlotsAt(int level) {
        int total = 0;
        for (Map.Entry<Integer, Integer> unlock : snapshot.extraPlots().entrySet()) {
            if (unlock.getKey() <= level) {
                total += unlock.getValue();
            }
        }
        return total;
    }

    /**
     * How many plots a level lets somebody hold as one, counting every unlock at or below it.
     *
     * <p>The same adding up as the extra plots, and the same reason. A server that wants no merging at all
     * writes none of these, and the setting in {@code config.conf} is the floor everybody starts from.
     */
    public int extraMergesAt(int level) {
        int total = 0;
        for (Map.Entry<Integer, Integer> unlock : snapshot.extraMerges().entrySet()) {
            if (unlock.getKey() <= level) {
                total += unlock.getValue();
            }
        }
        return total;
    }

    /**
     * Everything a level grants out of the operator's catalogues, counting every rung at or below it.
     *
     * <p>Written as {@code kind/id}, which is the same pair the unlock store and the shop speak in. An
     * entry granted by a level is <b>the fourth way of coming by one</b>, beside a node, a purchase and a
     * catalogue that asks for nothing. It is not a purchase: nothing is written down, so a player whose
     * best build falls back down the ladder loses it again, and that is what an operator naming it on a
     * rung means.
     */
    public java.util.Set<String> catalogueAt(int level) {
        return addedUpTo(snapshot.catalogue(), level);
    }

    /**
     * Every flag a level unlocks, whatever the world says about it.
     *
     * <p>A world locks a flag because most plots should not have it. A level is the operator saying that a
     * plot which has earned its way up may: it is the one unlock that is about the plot rather than about
     * the person, and it is read against the plot's own level for exactly that reason.
     */
    public java.util.Set<String> flagsAt(int level) {
        return addedUpTo(snapshot.flags(), level);
    }

    private static java.util.Set<String> addedUpTo(Map<Integer, java.util.List<String>> table, int level) {
        java.util.Set<String> given = new java.util.LinkedHashSet<>();
        for (Map.Entry<Integer, java.util.List<String>> unlock : table.entrySet()) {
            if (unlock.getKey() <= level) {
                given.addAll(unlock.getValue());
            }
        }
        return java.util.Set.copyOf(given);
    }

    /** How many levels there are, which the doctor reports. */
    public int levels() {
        return snapshot.curve().highest();
    }

    private LevelCurve curve(ConfigurationNode root) {
        ConfigurationNode written = root.node("curve");
        try {
            return new LevelCurve(
                    written.node("base").getLong(LevelCurve.DEFAULT.base()),
                    written.node("growth").getDouble(LevelCurve.DEFAULT.growth()),
                    written.node("highest").getInt(LevelCurve.DEFAULT.highest()));
        } catch (IllegalArgumentException wrong) {
            problems.accept("the level curve is not one a plot could climb: " + wrong.getMessage()
                    + ", so the shipped one is used");
            return LevelCurve.DEFAULT;
        }
    }

    private LevelWeights weights(ConfigurationNode root) {
        ConfigurationNode written = root.node("weights");
        Map<String, Long> read = new LinkedHashMap<>();
        for (String name : LevelWeights.NAMES) {
            read.put(name, written.node(name).getLong(LevelWeights.DEFAULT.of(name)));
        }
        try {
            return new LevelWeights(read);
        } catch (IllegalArgumentException wrong) {
            problems.accept("a level weight is not one we can count: " + wrong.getMessage()
                    + ", so the shipped weights are used");
            return LevelWeights.DEFAULT;
        }
    }

    /**
     * A list a level grants, by rung.
     *
     * <p>The same walk as the numbers beside it and a different shape, because these unlocks are names and
     * not amounts. Lowered on the way in, so an operator writing {@code Floor/Gold-Veined} gets what they
     * meant rather than nothing.
     */
    private Map<Integer, java.util.List<String>> granted(ConfigurationNode root, String what) {
        Map<Integer, java.util.List<String>> read = new LinkedHashMap<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> written :
                root.node("unlocks").childrenMap().entrySet()) {
            String level = String.valueOf(written.getKey());
            try {
                java.util.List<String> named = new java.util.ArrayList<>();
                for (ConfigurationNode one : written.getValue().node(what).childrenList()) {
                    String word = one.getString("").trim().toLowerCase(java.util.Locale.ROOT);
                    if (!word.isBlank()) {
                        named.add(word);
                    }
                }
                read.put(Integer.parseInt(level.trim()), java.util.List.copyOf(named));
            } catch (NumberFormatException notALevel) {
                problems.accept("'" + level + "' is not a level, so whatever it unlocks is ignored");
            }
        }
        return Map.copyOf(read);
    }

    /**
     * What each level unlocks of one kind, as an amount.
     *
     * <p>One reader for both amounts rather than two, because they are the same shape and the copy that
     * drifts is the one that forgets to add its unlocks up.
     */
    private Map<Integer, Integer> unlocks(ConfigurationNode root, String what) {
        Map<Integer, Integer> read = new LinkedHashMap<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> written :
                root.node("unlocks").childrenMap().entrySet()) {
            String level = String.valueOf(written.getKey());
            try {
                read.put(
                        Integer.parseInt(level.trim()),
                        written.getValue().node(what).getInt(0));
            } catch (NumberFormatException notALevel) {
                problems.accept("'" + level + "' is not a level, so whatever it unlocks is ignored");
            }
        }
        return Map.copyOf(read);
    }
}
