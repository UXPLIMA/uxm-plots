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

/**
 * Where an editor window gets its shape: {@code editor/<name>.conf}, one file per editor.
 *
 * <p>An editor is a window, and every window of ours is a file an operator can rewrite. This one holds no
 * words at all, only where the buttons sit and what they are made of: the label on a button and the title
 * over the window are catalogue keys, so a layout an operator moved and a language somebody translated can
 * never collide.
 *
 * <p>It is its own folder rather than a corner of {@code menus/}, because a menu there is a tile grid the
 * engine renders from a spec and this is not one: the buttons are built in code from what is editable, and
 * the file says where they land. Two different things in one folder would be two different grammars an
 * operator has to tell apart by reading them.
 *
 * <p>A file that is missing, unreadable or wrong costs that one editor its layout and nothing else: the
 * caller's own default is used and the reason goes to the console. An operator who mistyped a slot gets
 * their editor, not a plugin that will not load.
 */
public final class EditorLayouts {

    /** Where the editor layouts live, one file per editor. */
    public static final String FOLDER = "editor";

    /** Where an earlier release wrote them; every other plugin of ours calls the folder editor. */
    private static final String OLD_FOLDER = "editors";

    /**
     * Move the layouts an earlier release wrote to {@link #FOLDER}, once, before the shipped ones are written.
     * A folder whose new place is taken already stays where it is.
     *
     * @return whether the folder moved
     */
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

    /**
     * How far one click of a number button moves, and how far the value may go.
     *
     * <p>Here rather than in the code because a server that runs a contest for eight people and a server
     * that runs one for four hundred want different steps, and neither should have to click five hundred
     * times or ask us for a build.
     *
     * @param step what a plain click adds
     * @param shift what a shift-click multiplies that by
     * @param min the smallest the value may be
     * @param max the largest
     */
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

    /** One editor's file: where its buttons sit, and how far its number buttons move. */
    public record Editor(EntityEditorLayout layout, Map<String, Steps> numbers) {

        public Editor {
            Objects.requireNonNull(layout, "layout");
            numbers = Map.copyOf(Objects.requireNonNull(numbers, "numbers"));
        }

        /** How far {@code property}'s button moves, or {@code fallback} when the file says nothing about it. */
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

    /**
     * The layout the operator wrote for {@code name}, or {@code fallback} when they wrote none.
     *
     * @param fallback what the editor looks like with no file, which is what ships in the jar
     */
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
            // The layout record refuses a slot outside its own rows, which is the mistake an operator makes
            // when they shrink the window and forget a button. Their editor keeps the shipped shape.
            problems.accept(name + SUFFIX + " describes no window we can draw: " + wrong.getMessage());
        }
        return new Editor(fallback, Map.of());
    }

    /**
     * How far each number button moves, by the name the editor asks for it under.
     *
     * <p>A block that is wrong costs that one button its steps and nothing else. The editor's own default
     * is used, so a typo in a step size is a button that moves by one rather than a contest nobody can
     * edit.
     */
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

    /**
     * The slots the property buttons fill, in order, or the shipped ones when the file lists none.
     *
     * <p>A list shorter than the shipped one is read as written, and said. The window draws a button only
     * where there is a slot for it and says nothing about the rest, so the file an operator kept from an
     * older release would hide every button added since, with no line anywhere to say they exist. The
     * shipped list has one slot per button the editor can draw, which is what makes it the measure.
     */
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

    /**
     * Where the delete button sits, or nowhere.
     *
     * <p>A negative number is how a file says there is no delete button, because HOCON has no way to write
     * an absent integer that is not also the way to write a missing key.
     */
    private static OptionalInt deleteSlot(ConfigurationNode root, OptionalInt fallback) {
        ConfigurationNode written = root.node("delete-slot");
        if (written.virtual()) {
            return fallback;
        }
        int slot = written.getInt(-1);
        return slot < 0 ? OptionalInt.empty() : OptionalInt.of(slot);
    }

    /** A material the operator named, or the shipped one when the name is not a material. */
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
