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

    /**
     * The themes the operator wrote, by name.
     *
     * <p>Beside the appearance rather than in the shop's catalogue, because a theme is six values and a
     * catalogue entry is one name. The catalogue names one of these; this is what the name means.
     */
    private volatile java.util.Map<String, Look> themes = java.util.Map.of();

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
            Look shipped = lookOf(root.node("appearance"));
            look = shipped;
            // Read against the default rather than against nothing, so a theme that says one thing is a
            // theme that changes one thing. An operator writing "scale = 2" wants a bigger sign, not a
            // sign that has forgotten everything else they wrote.
            java.util.Map<String, Look> named = new java.util.LinkedHashMap<>();
            root.node("themes")
                    .childrenMap()
                    .forEach((name, written) -> named.put(
                            String.valueOf(name).trim().toLowerCase(java.util.Locale.ROOT), lookOf(written, shipped)));
            themes = java.util.Map.copyOf(named);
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

    /** How it is drawn, when the plot has chosen nothing of its own. */
    public Look appearance() {
        return look;
    }

    /**
     * How a sign is drawn on a plot whose owner chose a theme.
     *
     * <p>The operator's default when they chose none, and the operator's default when they chose one that
     * is not on offer any more. A name nothing answers is not an error: it is a choice that has been taken
     * out of the catalogue, and the sign going back to the server's own look is what every other
     * personality choice does in the same situation.
     */
    public Look appearanceOf(@org.jspecify.annotations.Nullable String theme) {
        if (theme == null || theme.isBlank()) {
            return look;
        }
        return themes.getOrDefault(theme.trim().toLowerCase(java.util.Locale.ROOT), look);
    }

    /** Every theme the operator wrote, which the shop and the doctor both want to know about. */
    public java.util.Set<String> themes() {
        return themes.keySet();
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
        return lookOf(node, PLAIN);
    }

    /** The same, with something other than the plainest look to fall back on line by line. */
    private Look lookOf(ConfigurationNode node, Look fallback) {
        return new Look(
                billboardOf(
                        node.node("billboard").getString(fallback.billboard().name())),
                node.node("see-through").getBoolean(fallback.seeThrough()),
                node.node("text-shadow").getBoolean(fallback.textShadow()),
                node.node("line-width").getInt(fallback.lineWidth()),
                (float) node.node("view-range").getDouble(fallback.viewRange()),
                (float) node.node("scale").getDouble(fallback.scale()));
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
