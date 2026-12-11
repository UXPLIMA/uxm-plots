package com.uxplima.plots.adapter.outbound;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import org.bukkit.Color;
import org.bukkit.entity.Display;
import org.bukkit.entity.Display.Brightness;
import org.bukkit.entity.TextDisplay.TextAlignment;

import net.kyori.adventure.text.Component;

import com.uxplima.uxmlib.packet.display.HologramAppearance;
import org.joml.Vector3f;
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

    /**
     * Everything about how the sign is drawn, read once and handed to the builder for each one.
     *
     * <p><b>The whole appearance block the library offers, which requirement thirty two asks for in those
     * words.</b> This held six of the thirteen for a long time: the face, the see through, the shadow, the
     * width, the range and the scale. The other seven were things the library could already do and no
     * operator of this plugin could ask for, which is the same shape as a shelf with nothing on it.
     *
     * <p>Every one of them is null when the operator wrote nothing, and a null is not sent. That is not
     * tidiness: the library's own defaults are what a hologram gets when nobody says otherwise, and a
     * plugin that sent a value of its own for each would be this plugin choosing what the library already
     * chose, and choosing it again on the day the library changes its mind.
     */
    public record Look(
            Display.Billboard billboard,
            boolean seeThrough,
            boolean textShadow,
            int lineWidth,
            float viewRange,
            float scale,
            @org.jspecify.annotations.Nullable Float scaleX,
            @org.jspecify.annotations.Nullable Float scaleY,
            @org.jspecify.annotations.Nullable Float scaleZ,
            @org.jspecify.annotations.Nullable Color glow,
            @org.jspecify.annotations.Nullable Color background,
            @org.jspecify.annotations.Nullable Byte textOpacity,
            @org.jspecify.annotations.Nullable Brightness brightness,
            @org.jspecify.annotations.Nullable TextAlignment alignment,
            @org.jspecify.annotations.Nullable Float shadowRadius,
            @org.jspecify.annotations.Nullable Float shadowStrength,
            float translateX,
            float translateY,
            float translateZ,
            float yaw,
            float pitch) {

        public Look {
            Objects.requireNonNull(billboard, "billboard");
        }

        private float axis(@org.jspecify.annotations.Nullable Float written) {
            return written == null ? scale : written;
        }

        /**
         * This look in the library's terms. Only what the operator wrote is set: the library's own answer is the
         * right one for everything else, and sending a value of ours would be choosing it for them twice. The
         * yaw and pitch are not here, because a sign faces the way its anchor does.
         */
        public HologramAppearance appearance() {
            HologramAppearance.Builder built = HologramAppearance.defaults().toBuilder()
                    .billboard(billboard)
                    .seeThrough(seeThrough)
                    .textShadow(textShadow)
                    .lineWidth(lineWidth)
                    .viewRange(viewRange)
                    .scale(new Vector3f(axis(scaleX), axis(scaleY), axis(scaleZ)))
                    .translation(new Vector3f(translateX, translateY, translateZ));
            if (glow != null) {
                built.glowArgb(glow.asARGB());
            }
            if (background != null) {
                built.background(background);
            }
            if (textOpacity != null) {
                built.textOpacity(Byte.toUnsignedInt(textOpacity));
            }
            if (brightness != null) {
                built.brightnessBlock(brightness.getBlockLight()).brightnessSky(brightness.getSkyLight());
            }
            if (alignment != null) {
                built.alignment(alignment);
            }
            if (shadowRadius != null) {
                built.shadowRadius(shadowRadius);
            }
            if (shadowStrength != null) {
                built.shadowStrength(shadowStrength);
            }
            return built.build();
        }
    }

    /** The way a sign over a plot's low-z edge faces the road beyond it. */
    private static final float ROAD_YAW = 180.0f;

    /**
     * What is drawn when the file says nothing: a sign that faces the reader and is readable.
     *
     * <p>Turned to face the road, which is 180 degrees: the sign hangs over the plot's low-z edge and the road
     * is on that side. At 0 a billboard that holds still faced into the plot, and from the road it could
     * not be read at all.
     */
    private static final Look PLAIN = new Look(
            Display.Billboard.CENTER,
            false,
            true,
            200,
            1.0f,
            1.0f,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            0.0f,
            0.0f,
            0.0f,
            ROAD_YAW,
            0.0f);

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
        return linesFor(words, java.util.function.UnaryOperator.identity());
    }

    /**
     * The lines as one reader sees them: a line written as {@code @key} is first read through {@code read}, the
     * catalogue line in that reader's language, and the plot's words are written into it after.
     */
    public List<Component> linesFor(
            java.util.Map<String, String> words, java.util.function.UnaryOperator<String> read) {
        Objects.requireNonNull(words, "words");
        Objects.requireNonNull(read, "read");
        List<Component> drawn = new ArrayList<>();
        for (String written : lines) {
            String line = read.apply(written);
            if (namesOnlyEmptyWords(line, words)) {
                continue;
            }
            String filled = fill(line, words);
            if (hasWords(filled)) {
                drawn.add(com.uxplima.uxmlib.text.Text.mini(filled));
            }
        }
        return List.copyOf(drawn);
    }

    /**
     * Whether every word this line names came back empty.
     *
     * <p>The line is judged by its words, not by what is left after filling them. "won %plot_honours% times"
     * on a plot that has won nothing fills to "won  times", which has letters in it and is still a line about
     * nothing: it floated on every plot that had not won, and "tipped" on every plot nobody had tipped. A
     * line naming no word of ours is the operator's own text and is always drawn, and a word we do not know
     * is not counted, so a typo stays visible rather than hiding its line.
     */
    private static boolean namesOnlyEmptyWords(String line, java.util.Map<String, String> words) {
        boolean namesOne = false;
        for (java.util.Map.Entry<String, String> word : words.entrySet()) {
            if (line.contains("%" + word.getKey() + "%")) {
                if (!word.getValue().isEmpty()) {
                    return false;
                }
                namesOne = true;
            }
        }
        return namesOne;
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
                (float) node.node("scale").getDouble(fallback.scale()),
                floatOf(node.node("scale-x"), fallback.scaleX()),
                floatOf(node.node("scale-y"), fallback.scaleY()),
                floatOf(node.node("scale-z"), fallback.scaleZ()),
                colourOf(node.node("glow"), fallback.glow()),
                colourOf(node.node("background"), fallback.background()),
                byteOf(node.node("text-opacity"), fallback.textOpacity()),
                brightnessOf(node.node("brightness"), fallback.brightness()),
                alignmentOf(node.node("alignment"), fallback.alignment()),
                floatOf(node.node("shadow-radius"), fallback.shadowRadius()),
                floatOf(node.node("shadow-strength"), fallback.shadowStrength()),
                (float) node.node("translate-x").getDouble(fallback.translateX()),
                (float) node.node("translate-y").getDouble(fallback.translateY()),
                (float) node.node("translate-z").getDouble(fallback.translateZ()),
                (float) node.node("yaw").getDouble(fallback.yaw()),
                (float) node.node("pitch").getDouble(fallback.pitch()));
    }

    /**
     * A colour an operator wrote, as {@code #rrggbb}.
     *
     * <p>Unwritten is not black. A colour nobody asked for is the library's own answer, and sending black
     * instead would be this plugin deciding that every sign on every server has a black glow.
     */
    private @org.jspecify.annotations.Nullable Color colourOf(
            ConfigurationNode node, @org.jspecify.annotations.Nullable Color fallback) {
        String written = node.getString("");
        if (written.isBlank()) {
            return fallback;
        }
        String wanted = written.trim().startsWith("#") ? written.trim().substring(1) : written.trim();
        try {
            return Color.fromRGB(Integer.parseInt(wanted, 16));
        } catch (IllegalArgumentException notAColour) {
            problems.accept(FILE + " has a colour it cannot read: " + written);
            return fallback;
        }
    }

    /** How bright the text is held at, which the library wants as a block level and a sky level. */
    private @org.jspecify.annotations.Nullable Brightness brightnessOf(
            ConfigurationNode node, @org.jspecify.annotations.Nullable Brightness fallback) {
        if (node.virtual()) {
            return fallback;
        }
        int block = node.node("block").getInt(-1);
        int sky = node.node("sky").getInt(-1);
        if (block < 0 || sky < 0) {
            problems.accept(FILE + " has a brightness without both a block and a sky level");
            return fallback;
        }
        return new Brightness(Math.min(15, block), Math.min(15, sky));
    }

    /** Where a line sits in the width the operator gave it. */
    private @org.jspecify.annotations.Nullable TextAlignment alignmentOf(
            ConfigurationNode node, @org.jspecify.annotations.Nullable TextAlignment fallback) {
        String written = node.getString("");
        if (written.isBlank()) {
            return fallback;
        }
        for (TextAlignment alignment : TextAlignment.values()) {
            if (alignment.name().equalsIgnoreCase(written.trim())) {
                return alignment;
            }
        }
        problems.accept(FILE + " has an alignment that is not one we know: " + written);
        return fallback;
    }

    /**
     * A number between nothing at all and a byte, which is a ternary away from a fault.
     *
     * <p>Written as an {@code if} and never as {@code virtual() ? fallback : (byte) ...}. A conditional
     * whose other arm is a primitive is a primitive, so the compiler unboxes the fallback to reach it and
     * an unwritten key with nothing to fall back on throws instead of staying unwritten.
     */
    private static @org.jspecify.annotations.Nullable Byte byteOf(
            ConfigurationNode node, @org.jspecify.annotations.Nullable Byte fallback) {
        if (node.virtual()) {
            return fallback;
        }
        return (byte) Math.clamp(node.getInt(255), -1, 255);
    }

    /** The same, for a number the library wants as a float and does not want at all until it is written. */
    private static @org.jspecify.annotations.Nullable Float floatOf(
            ConfigurationNode node, @org.jspecify.annotations.Nullable Float fallback) {
        if (node.virtual()) {
            return fallback;
        }
        return (float) node.getDouble(0.0d);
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
