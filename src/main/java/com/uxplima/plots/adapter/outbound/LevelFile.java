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

@NullMarked
public final class LevelFile {

    public static final String FILE = "levels.conf";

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

    public int extraPlotsAt(int level) {
        int total = 0;
        for (Map.Entry<Integer, Integer> unlock : snapshot.extraPlots().entrySet()) {
            if (unlock.getKey() <= level) {
                total += unlock.getValue();
            }
        }
        return total;
    }

    public int extraMergesAt(int level) {
        int total = 0;
        for (Map.Entry<Integer, Integer> unlock : snapshot.extraMerges().entrySet()) {
            if (unlock.getKey() <= level) {
                total += unlock.getValue();
            }
        }
        return total;
    }

    public java.util.Set<String> catalogueAt(int level) {
        return addedUpTo(snapshot.catalogue(), level);
    }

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
