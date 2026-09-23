package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every setting a world or a contest holds as one value has a button in its editor, or a written reason.
 *
 * <p>Requirement eighty three says both are built in game. The contest editor shipped with no way to set
 * the entry fee, the judging split, the dwell time, the jury node or what becomes of handed-out ground, and
 * the world editor with no way to set the visit policy the world file had just learned. Each was one value,
 * and each was missing because a setting was added to a file and nothing asked whether its window grew
 * with it.
 *
 * <p>Some settings are not the window's on purpose, and each is named below with the reason beside it: what
 * is written into the chunks when a world is generated, what is a list an operator writes, what is a long
 * job rather than a setting. A setting with no button and no reason is the one this fails on.
 */
final class EveryOneValueSettingHasAButtonTest {

    private static final Path GUI =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "gui");
    private static final Path RESOURCES = Path.of("src", "main", "resources");

    /** A path a button writes: {@code List.of("price", "first")}. */
    private static final Pattern PATH =
            Pattern.compile("List\\.of\\(\\s*(\"[a-z-]+\"(?:\\s*,\\s*\"[a-z-]+\")*)\\s*\\)");

    private static final Pattern NAME = Pattern.compile("\"([a-z-]+)\"");

    private static final String IN_THE_CHUNKS =
            "written into the chunks when the world is generated; changing it moves no block";

    private static final String A_LIST =
            "a list an operator writes, and a chest is a worse place to write one than a file";

    /** What the world editor leaves to the file, and why. */
    private static final Map<String, String> WORLD_LEAVES = Map.ofEntries(
            Map.entry("plot-size", IN_THE_CHUNKS),
            Map.entry("road-size", IN_THE_CHUNKS),
            Map.entry("origin", IN_THE_CHUNKS),
            Map.entry("bottom-y", IN_THE_CHUNKS),
            Map.entry("layers", IN_THE_CHUNKS),
            Map.entry("walls", IN_THE_CHUNKS),
            Map.entry("road-material", IN_THE_CHUNKS),
            Map.entry("biome", IN_THE_CHUNKS),
            Map.entry("flags", "a flag is one of many, each set on the plot or in the file"),
            Map.entry("locked-flags", A_LIST),
            Map.entry("patterns", "a catalogue, and requirement 84 keeps catalogues in files"),
            Map.entry("biomes", "a catalogue, and requirement 84 keeps catalogues in files"),
            Map.entry("entities.per-type", "keyed by entity names the operator writes"),
            Map.entry("game-mode.on-entering", A_LIST),
            Map.entry("game-mode.on-leaving", A_LIST),
            Map.entry("pre-generation", "a job run once over the world, not a setting of it"),
            Map.entry(
                    "create-world",
                    "read once on start, before the world exists, and the editor opens on one that does"));

    /** What the contest editor leaves to the file, and why. */
    private static final Map<String, String> CONTEST_LEAVES = Map.of(
            "judging.jury", A_LIST,
            "judging.categories", A_LIST,
            "rewards", "a ladder of rungs, each a list of its own",
            "effects", A_LIST);

    @Test
    @DisplayName("every one value world setting has a button or a reason")
    void everyWorldSettingHasAButton() throws IOException {
        assertThat(unreached("WorldEditor", "worlds/creative.conf", WORLD_LEAVES))
                .describedAs("a world setting with no button and no reason here is one an operator cannot"
                        + " set in game. Give it a button, or name it in WORLD_LEAVES with why")
                .isEmpty();
    }

    @Test
    @DisplayName("every one value contest setting has a button or a reason")
    void everyContestSettingHasAButton() throws IOException {
        assertThat(unreached("ContestEditor", "contests/example.conf", CONTEST_LEAVES))
                .describedAs("a contest setting with no button and no reason here is one an operator cannot"
                        + " set in game. Give it a button, or name it in CONTEST_LEAVES with why")
                .isEmpty();
    }

    @Test
    @DisplayName("every reason names a key the shipped file has, so the list cannot excuse a ghost")
    void everyReasonIsForARealKey() throws IOException {
        List<String> ghosts = new ArrayList<>();
        ghosts.addAll(ghosts("worlds/creative.conf", WORLD_LEAVES));
        ghosts.addAll(ghosts("contests/example.conf", CONTEST_LEAVES));

        assertThat(ghosts)
                .describedAs("a reason for a key the file no longer has excuses whatever takes its name next")
                .isEmpty();
    }

    private static List<String> unreached(String editor, String file, Map<String, String> leaves) throws IOException {
        Set<String> written = pathsIn(editor);
        assertThat(written)
                .describedAs("no path was found in " + editor + ", which is a pattern that stopped matching")
                .isNotEmpty();
        List<String> unreached = new ArrayList<>();
        for (String setting : settingsOf(file)) {
            if (!written.contains(setting) && !leftToTheFile(setting, leaves)) {
                unreached.add(file + ": " + setting);
            }
        }
        return unreached;
    }

    private static List<String> ghosts(String file, Map<String, String> leaves) throws IOException {
        ConfigurationNode root = load(file);
        List<String> ghosts = new ArrayList<>();
        for (String reasoned : leaves.keySet()) {
            // Asked of the tree rather than of its values: a block the file ships empty, like a world's
            // flags, is still a block the file has.
            if (root.node((Object[]) reasoned.split("\\.", -1)).virtual()) {
                ghosts.add(file + ": " + reasoned);
            }
        }
        return ghosts;
    }

    private static ConfigurationNode load(String file) throws IOException {
        return HoconConfigurationLoader.builder()
                .path(RESOURCES.resolve(file))
                .build()
                .load();
    }

    private static boolean leftToTheFile(String setting, Map<String, String> leaves) {
        return leaves.keySet().stream()
                .anyMatch(reasoned -> setting.equals(reasoned) || setting.startsWith(reasoned + "."));
    }

    /** Every path a button of this editor writes, dotted. */
    private static Set<String> pathsIn(String editor) throws IOException {
        String code = Files.readString(GUI.resolve(editor + ".java"), StandardCharsets.UTF_8);
        Set<String> paths = new LinkedHashSet<>();
        Matcher found = PATH.matcher(code);
        while (found.find()) {
            Matcher names = NAME.matcher(found.group(1));
            List<String> parts = new ArrayList<>();
            while (names.find()) {
                parts.add(names.group(1));
            }
            paths.add(String.join(".", parts));
        }
        return paths;
    }

    /** Every setting of a shipped file: each value, and each list taken whole. */
    private static Set<String> settingsOf(String file) throws IOException {
        ConfigurationNode root = load(file);
        Set<String> found = new LinkedHashSet<>();
        collect(root, "", found);
        return found;
    }

    private static void collect(ConfigurationNode node, String prefix, Set<String> into) {
        if (node.isMap()) {
            node.childrenMap()
                    .forEach((name, child) ->
                            collect(child, prefix.isEmpty() ? name.toString() : prefix + "." + name, into));
            return;
        }
        if (!prefix.isEmpty()) {
            into.add(prefix);
        }
    }
}
