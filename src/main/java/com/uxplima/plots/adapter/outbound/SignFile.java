package com.uxplima.plots.adapter.outbound;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import org.bukkit.entity.Display;

import net.kyori.adventure.text.Component;

import com.uxplima.uxmlib.hologram.Holograms;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Reads {@code hologram.conf}: what the sign over a plot says and what it looks like.
 *
 * <p>The lines are MiniMessage with the plugin's own words in them, the same {@code %plot_owner%} a window
 * tile and a scoreboard placeholder write. So an operator who wants the level on the sign writes
 * {@code %plot_level%} and nothing in Java changes, and the number they read there is the number the panel
 * shows.
 *
 * <p>The appearance is the library's whole appearance block, read out of the same file. Nothing here
 * decides what a hologram looks like: it reads what was written and hands it to the builder.
 *
 * <p>No file at all means no signs, which is a perfectly good answer for a server that wants none.
 */
@NullMarked
public final class SignFile {

    /** What the file is called under the plugin's folder. */
    public static final String FILE = "hologram.conf";

    /** Everything about how the sign is drawn, read once and handed to the builder for each one. */
    public record Look(
            Display.Billboard billboard,
            boolean seeThrough,
            boolean textShadow,
            int lineWidth,
            float viewRange,
            float scale) {

        public Look {
            Objects.requireNonNull(billboard, "billboard");
        }

        /** Put this on a builder, which is the one place the library's appearance block is set. */
        public void applyTo(Holograms.Builder builder) {
            Objects.requireNonNull(builder, "builder");
            builder.billboard(billboard)
                    .seeThrough(seeThrough)
                    .textShadow(textShadow)
                    .lineWidth(lineWidth)
                    .viewRange(viewRange)
                    .scale(scale);
        }
    }

    /** What is drawn when the file says nothing: a sign that faces the reader and is readable. */
    private static final Look PLAIN = new Look(Display.Billboard.CENTER, false, true, 200, 1.0f, 1.0f);

    private final Path file;
    private final Consumer<String> problems;

    private volatile List<String> lines = List.of();
    private volatile Look look = PLAIN;
    private volatile double height = 2.5d;
    private volatile boolean enabled;

    public SignFile(Path file, Consumer<String> problems) {
        this.file = Objects.requireNonNull(file, "file");
        this.problems = Objects.requireNonNull(problems, "problems");
        load();
    }

    /** Read the file again, replacing what is held in one go. */
    public void load() {
        if (!Files.isRegularFile(file)) {
            enabled = false;
            lines = List.of();
            return;
        }
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            List<String> read = new ArrayList<>(root.node("lines").getList(String.class, List.of()));
            // Swapped whole rather than edited, so a sweep halfway through a reload never draws half a
            // sign written half in the old file and half in the new one.
            lines = List.copyOf(read);
            look = lookOf(root.node("appearance"));
            height = root.node("height").getDouble(2.5d);
            enabled = root.node("enabled").getBoolean(true) && !read.isEmpty();
        } catch (IOException unreadable) {
            problems.accept(FILE + " could not be read: " + unreadable.getMessage());
            enabled = false;
        }
    }

    /** Whether a sign is drawn at all. */
    public boolean enabled() {
        return enabled;
    }

    /** How far above the ground it hangs. */
    public double height() {
        return height;
    }

    /** How it is drawn. */
    public Look appearance() {
        return look;
    }

    /** How many lines the operator wrote, which the doctor reports. */
    public int lineCount() {
        return lines.size();
    }

    /**
     * What the sign over one plot says.
     *
     * <p>A line whose words all come back empty is dropped rather than drawn as a gap. A plot nobody has
     * rated has no rating, and a blank line floating between the owner and the tags reads as a defect.
     *
     * <p>Whether a line is empty is asked of what a reader would see, not of the text: a line that is
     * nothing but {@code <dim>} and {@code <body>} is a line with no words in it, and a check on the
     * string would have drawn every one of them.
     */
    public List<Component> linesFor(java.util.Map<String, String> words) {
        Objects.requireNonNull(words, "words");
        List<Component> drawn = new ArrayList<>();
        for (String line : lines) {
            String filled = fill(line, words);
            if (hasWords(filled)) {
                drawn.add(com.uxplima.uxmlib.text.Text.mini(filled));
            }
        }
        return List.copyOf(drawn);
    }

    /**
     * Whether a line has anything a reader would see.
     *
     * <p>The tags are taken out and what is left is looked at. Done here rather than by rendering, because
     * this has to give the same answer with the theme installed and without it, and an unknown tag is left
     * standing by MiniMessage rather than dropped.
     */
    private static boolean hasWords(String line) {
        return !line.replaceAll("<[^<>]*>", "").isBlank();
    }

    /** The one vocabulary, written into a line the operator wrote. */
    private static String fill(String line, java.util.Map<String, String> words) {
        String filled = line;
        for (java.util.Map.Entry<String, String> word : words.entrySet()) {
            filled = filled.replace("%" + word.getKey() + "%", word.getValue());
        }
        return filled;
    }

    private Look lookOf(ConfigurationNode node) {
        return new Look(
                billboardOf(node.node("billboard").getString(Display.Billboard.CENTER.name())),
                node.node("see-through").getBoolean(false),
                node.node("text-shadow").getBoolean(true),
                node.node("line-width").getInt(200),
                (float) node.node("view-range").getDouble(1.0d),
                (float) node.node("scale").getDouble(1.0d));
    }

    private Display.Billboard billboardOf(String written) {
        for (Display.Billboard billboard : Display.Billboard.values()) {
            if (billboard.name().equalsIgnoreCase(written.trim())) {
                return billboard;
            }
        }
        problems.accept(FILE + " says the sign faces '" + written + "', which is not one of "
                + java.util.Arrays.toString(Display.Billboard.values()) + ", so it faces the reader");
        return Display.Billboard.CENTER;
    }
}
