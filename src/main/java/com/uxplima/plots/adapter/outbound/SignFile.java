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

@NullMarked
public final class SignFile {

    public static final String FILE = "hologram.conf";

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

    private static final float ROAD_YAW = 180.0f;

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

    private volatile java.util.Map<String, Look> themes = java.util.Map.of();

    private volatile double height = 2.5d;
    private volatile boolean enabled;

    public SignFile(Path file, Consumer<String> problems) {
        this.file = Objects.requireNonNull(file, "file");
        this.problems = Objects.requireNonNull(problems, "problems");
        load();
    }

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
            lines = List.copyOf(read);
            Look shipped = lookOf(root.node("appearance"));
            look = shipped;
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

    public boolean enabled() {
        return enabled;
    }

    public double height() {
        return height;
    }

    public Look appearance() {
        return look;
    }

    public Look appearanceOf(@org.jspecify.annotations.Nullable String theme) {
        if (theme == null || theme.isBlank()) {
            return look;
        }
        return themes.getOrDefault(theme.trim().toLowerCase(java.util.Locale.ROOT), look);
    }

    public java.util.Set<String> themes() {
        return themes.keySet();
    }

    public int lineCount() {
        return lines.size();
    }

    public List<Component> linesFor(java.util.Map<String, String> words) {
        return linesFor(words, java.util.function.UnaryOperator.identity());
    }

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

    private static boolean hasWords(String line) {
        return !line.replaceAll("<[^<>]*>", "").isBlank();
    }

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

    private static @org.jspecify.annotations.Nullable Byte byteOf(
            ConfigurationNode node, @org.jspecify.annotations.Nullable Byte fallback) {
        if (node.virtual()) {
            return fallback;
        }
        return (byte) Math.clamp(node.getInt(255), -1, 255);
    }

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
