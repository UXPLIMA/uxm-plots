package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.google.common.base.Splitter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every setting a world file may carry is one the shipped world file shows.
 *
 * <p>{@code EverySettingIsShownTest} holds this for {@code config.conf} and stops at the one file
 * {@code PluginSettings} reads. A plot world is a second file with its own reader and its own settings, and
 * it is the file an operator copies: they take {@code creative.conf}, rename it, and edit what is in it.
 * A setting the reader reads and that file never shows is therefore worse here than in the main
 * configuration, because the copy is where every world after the first comes from.
 *
 * <p>It was nearly real the day a price was added. The reader learned {@code price.first},
 * {@code price.curve} and three more, and a shipped world file with no price block would have meant every
 * world an operator ever made was free with no way to discover otherwise.
 *
 * <p>A block that is deliberately absent is still shown, commented out with the reason. That is the shape
 * the shipped files already use and it is what the check reads: comments count, because a block an
 * operator uncomments is a block they found.
 */
final class EveryWorldSettingIsShownTest {

    private static final Path READER = Path.of(
            "src", "main", "java", "com", "uxplima", "plots", "adapter", "outbound", "world", "PlotWorldFiles.java");

    /** Everything that reads a world file: the reader itself and the codec it hands the shape to. */
    private static final Path READERS =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "outbound", "world");

    /**
     * Blocks whose children are the operator's own words rather than settings we name.
     *
     * <p>A pattern is called whatever its author called it, a biome entry likewise, a flag block is keyed
     * by flag names and a per type cap by entity names. Their children cannot be asked to appear in a
     * reader, so the block is what is asked for and everything under it rides on that.
     */
    private static final Set<String> OPERATOR_NAMED =
            Set.of("patterns", "biomes", "flags", "locked-flags", "per-type", "layers");

    private static final Path WORLDS = Path.of("src", "main", "resources", "worlds");

    /** {@code node("price", "first")} and {@code node("biome")}, by the names they walk. */
    private static final Pattern NODE = Pattern.compile("\\.node\\(\\s*((?:\"[a-z0-9][a-z0-9-]*\"\\s*,?\\s*)+)\\)");

    /** One name inside such a call. */
    private static final Pattern NAME = Pattern.compile("\"([a-z0-9][a-z0-9-]*)\"");

    /**
     * The names the reader walks that no world file has to answer.
     *
     * <p>A layer list names its own entries and a flag block is keyed by flag names, so their children are
     * whatever an operator wrote rather than a fixed set. Naming them here is narrower than skipping every
     * name the check cannot see through.
     */
    private static final Set<String> NOT_A_SETTING = Set.of("layers", "flags");

    @Test
    @DisplayName("every name the world reader walks appears in the shipped world file")
    void everyworldSettingIsShown() throws IOException {
        String shipped = shipped();
        List<String> hidden = new ArrayList<>();

        for (String name : walked()) {
            if (NOT_A_SETTING.contains(name) || shipped.contains(name)) {
                continue;
            }
            hidden.add(name);
        }

        assertThat(hidden)
                .describedAs("A world setting the reader reads and the shipped world file never shows is a"
                        + " setting no operator will find, and the shipped file is the one they copy for"
                        + " every world after the first. Show it, or comment it out with the reason.")
                .isEmpty();
    }

    @Test
    @DisplayName("every key the shipped world file writes is one the reader reads")
    void everyshippedWorldKeyIsRead() throws IOException {
        Set<String> read = walkedByEverything();
        List<String> dead = new ArrayList<>();

        for (Path file : worldFiles()) {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            for (String path : leavesOf(root)) {
                if (isRead(read, path)) {
                    continue;
                }
                dead.add(file.getFileName() + ": " + path);
            }
        }

        // The other direction, and the one this file was missing. config.conf has had both since it was
        // written: a setting the reader reads must be shown, and a key the file shows must be read. The
        // world file had only the first, so a key an operator writes, tunes and waits on could sit in the
        // file they copy for every world they ever make, with nothing anywhere to say it does nothing.
        assertThat(dead)
                .describedAs("a key the shipped world file writes and no reader reads is a promise the"
                        + " code does not keep. An operator cannot tell it from a value that did not take"
                        + " effect, and this is the file every world after the first is copied from.")
                .isEmpty();
    }

    /** Whether this key and every block it sits under is read, or it sits under a block the operator names. */
    private static boolean isRead(Set<String> read, String path) {
        for (String segment : Splitter.on('.').split(path)) {
            if (OPERATOR_NAMED.contains(segment)) {
                return true;
            }
        }
        // Every segment, not only the leaf. A block the reader never opens is dead even when a key inside it
        // shares a name with one the reader does know: price { first } is read, and a
        // resale { first } beside it would pass on the leaf alone.
        for (String segment : Splitter.on('.').split(path)) {
            if (!read.contains(segment)) {
                return false;
            }
        }
        return true;
    }

    /** Every leaf of a tree, as a dotted path. */
    private static List<String> leavesOf(ConfigurationNode node) {
        List<String> found = new ArrayList<>();
        collect(node, "", found);
        return found;
    }

    private static void collect(ConfigurationNode node, String prefix, List<String> into) {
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

    /** Every name walked by anything that reads a world file. */
    private static Set<String> walkedByEverything() throws IOException {
        Set<String> found = new LinkedHashSet<>();
        try (Stream<Path> files = Files.list(READERS)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher nodes = NODE.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (nodes.find()) {
                    Matcher names = NAME.matcher(nodes.group(1));
                    while (names.find()) {
                        found.add(names.group(1));
                    }
                }
            }
        }
        return found;
    }

    @Test
    @DisplayName("the shipped world file parses, because an operator's first world is a copy of it")
    void theshippedWorldParses() throws IOException {
        for (Path file : worldFiles()) {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            assertThat(root.childrenMap())
                    .describedAs("%s reads as an empty world, so every world copied from it would be one", file)
                    .isNotEmpty();
        }
    }

    @Test
    @DisplayName("the reader was really read, so a clean pass is not an empty scan")
    void thereaderWasRead() throws IOException {
        assertThat(walked())
                .describedAs("the world reader walks named nodes, so a scan of it that finds none is broken")
                .hasSizeGreaterThan(5);
    }

    /** Every name the reader walks a node by. */
    private static Set<String> walked() throws IOException {
        Set<String> found = new LinkedHashSet<>();
        Matcher nodes = NODE.matcher(Files.readString(READER, StandardCharsets.UTF_8));
        while (nodes.find()) {
            Matcher names = NAME.matcher(nodes.group(1));
            while (names.find()) {
                found.add(names.group(1));
            }
        }
        return found;
    }

    /** Every shipped world file, run together, comments and all. */
    private static String shipped() throws IOException {
        StringBuilder all = new StringBuilder();
        for (Path file : worldFiles()) {
            all.append(Files.readString(file, StandardCharsets.UTF_8)).append('\n');
        }
        return all.toString();
    }

    private static List<Path> worldFiles() throws IOException {
        try (Stream<Path> files = Files.walk(WORLDS)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".conf"))
                    .toList();
        }
    }
}
