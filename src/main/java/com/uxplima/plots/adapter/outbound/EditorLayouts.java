package com.uxplima.plots.adapter.outbound;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.Consumer;

import org.bukkit.Material;

import com.uxplima.uxmlib.menu.EntityEditorLayout;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

public final class EditorLayouts {

    public static final String FOLDER = "editor";

    private static final String OLD_FOLDER = "editors";

    public static boolean moveOldFolder(java.nio.file.Path dataFolder) {
        java.nio.file.Path old = dataFolder.resolve(OLD_FOLDER);
        java.nio.file.Path now = dataFolder.resolve(FOLDER);
        if (!java.nio.file.Files.isDirectory(old) || java.nio.file.Files.exists(now)) {
            return false;
        }
        try {
            java.nio.file.Files.move(old, now);
            return true;
        } catch (java.io.IOException failed) {
            throw new java.io.UncheckedIOException("cannot move " + old + " to " + now, failed);
        }
    }

    private static final String SUFFIX = ".conf";

    public record Steps(long step, long shift, long min, long max) {

        public Steps {
            if (step <= 0L) {
                throw new IllegalArgumentException("a button that steps by " + step + " is a button nothing moves");
            }
            if (shift <= 0L) {
                throw new IllegalArgumentException("a shift click multiplies by " + shift + ", which moves nothing");
            }
            if (min > max) {
                throw new IllegalArgumentException("a number cannot be at least " + min + " and at most " + max);
            }
        }
    }

    public record Editor(EntityEditorLayout layout, Map<String, Steps> numbers) {

        public Editor {
            Objects.requireNonNull(layout, "layout");
            numbers = Map.copyOf(Objects.requireNonNull(numbers, "numbers"));
        }

        public Steps stepsFor(String property, Steps fallback) {
            Objects.requireNonNull(property, "property");
            Objects.requireNonNull(fallback, "fallback");
            return numbers.getOrDefault(property, fallback);
        }
    }

    private final Path folder;
    private final Consumer<String> problems;

    public EditorLayouts(Path dataFolder, Consumer<String> problems) {
        this.folder = Objects.requireNonNull(dataFolder, "dataFolder").resolve(FOLDER);
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    public Editor read(String name, EntityEditorLayout fallback) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(fallback, "fallback");
        Path file = folder.resolve(name + SUFFIX);
        if (!Files.isRegularFile(file)) {
            return new Editor(fallback, Map.of());
        }
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            return new Editor(
                    new EntityEditorLayout(
                            root.node("rows").getInt(fallback.rows()),
                            slots(root, fallback.propertySlots(), name),
                            root.node("back-slot").getInt(fallback.backSlot()),
                            deleteSlot(root, fallback.deleteSlot()),
                            material(root.node("back-icon").getString(""), fallback.backIcon()),
                            material(root.node("delete-icon").getString(""), fallback.deleteIcon()),
                            material(root.node("filler").getString(""), fallback.filler())),
                    numbers(root, name));
        } catch (ConfigurateException unreadable) {
            problems.accept(name + SUFFIX + " could not be read: " + unreadable.getMessage());
        } catch (IllegalArgumentException wrong) {
            problems.accept(name + SUFFIX + " describes no window we can draw: " + wrong.getMessage());
        }
        return new Editor(fallback, Map.of());
    }

    private Map<String, Steps> numbers(ConfigurationNode root, String name) {
        Map<String, Steps> found = new LinkedHashMap<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> written :
                root.node("numbers").childrenMap().entrySet()) {
            String property = String.valueOf(written.getKey());
            ConfigurationNode node = written.getValue();
            try {
                found.put(
                        property,
                        new Steps(
                                node.node("step").getLong(1L),
                                node.node("shift").getLong(10L),
                                node.node("min").getLong(0L),
                                node.node("max").getLong(Integer.MAX_VALUE)));
            } catch (IllegalArgumentException wrong) {
                problems.accept(
                        name + SUFFIX + " steps '" + property + "' by nothing we can use: " + wrong.getMessage());
            }
        }
        return found;
    }

    private List<Integer> slots(ConfigurationNode root, List<Integer> fallback, String name) {
        List<Integer> written = new ArrayList<>();
        for (ConfigurationNode slot : root.node("property-slots").childrenList()) {
            written.add(slot.getInt());
        }
        if (written.isEmpty()) {
            return fallback;
        }
        if (written.size() < fallback.size()) {
            problems.accept(name + SUFFIX + " places " + written.size() + " buttons and the editor has "
                    + fallback.size() + ", so the last " + (fallback.size() - written.size())
                    + " are not drawn. Add their slots to property-slots, or delete the file for the"
                    + " shipped shape.");
        }
        return written;
    }

    private static OptionalInt deleteSlot(ConfigurationNode root, OptionalInt fallback) {
        ConfigurationNode written = root.node("delete-slot");
        if (written.virtual()) {
            return fallback;
        }
        int slot = written.getInt(-1);
        return slot < 0 ? OptionalInt.empty() : OptionalInt.of(slot);
    }

    private Material material(String named, Material fallback) {
        if (named.isBlank()) {
            return fallback;
        }
        Material found = Material.matchMaterial(named);
        if (found == null) {
            problems.accept("there is no block or item called \"" + named + "\"");
            return fallback;
        }
        return found;
    }
}
