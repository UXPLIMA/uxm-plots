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
import java.util.stream.Stream;

import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.application.message.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Fails when the catalogue ships a line the plugin cannot reach.
 *
 * <p>This is {@code EveryKeyIsReadTest} the other way round. That one walks {@link Keys} and asks whether
 * anything says each one; this walks the file and asks whether each line is a key at all. Neither can see
 * what the other sees, and the gap between them is real: a block pasted into the wrong place in a
 * catalogue is answered by nothing, named by nothing, and declared by nothing, so every guard in this
 * repository was happy with it.
 *
 * <p>It was real here. A slice that added the rating lines put a second copy of them inside the panel's own
 * menu block, where they read as {@code menu.panel.rate.rated} and nothing on earth would ever draw them.
 * HOCON parsed it, both languages agreed with each other because both were pasted, and the build was green.
 * The only thing that could have caught it is this direction.
 *
 * <p>English alone. {@code CatalogStyleTest} proves every other language answers the same paths, so a line
 * that is wrong in one is wrong in all of them, and reading one file says it once instead of once per
 * language.
 */
final class EveryLineShippedIsReadTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path ENGLISH = RESOURCES.resolve("messages").resolve("messages_en.conf");

    /**
     * The blocks uxmLib reads by path rather than through a constant of ours.
     *
     * <p>The same two {@code EveryKeyIsReadTest} allows, for the same reason: the command layer looks its
     * own paths up by name, and so does the library's tile renderer. The third is the window engine's words on a
     * Bedrock form, read by the names in its {@code MenuKeys}, which {@code EveryFormWordIsWrittenTest} holds to.
     * Everything else in the file has to be a key this plugin holds or a name a window writes.
     */
    private static final List<String> LIBRARY_BLOCKS = List.of("command.", "menu.lore.", "gui.");

    @Test
    @DisplayName("every line the English catalogue ships is a key we hold or a name a window writes")
    void everyLineShippedIsRead() throws IOException {
        Set<String> keys = new LinkedHashSet<>();
        for (Keys key : Keys.values()) {
            keys.add(key.path());
        }
        Set<String> namedInWindows = namesInResources();
        // A currency's name is read by the id currencies.conf gives it, which is the operator's word and not
        // a constant of ours. So a currency line is read when, and only when, the shipped file declares that
        // id: a line for a currency nobody declares is still an orphan.
        Set<String> currencies = new LinkedHashSet<>();
        HoconConfigurationLoader.builder()
                .path(RESOURCES.resolve("currencies.conf"))
                .build()
                .load()
                .node("currencies")
                .childrenMap()
                .keySet()
                .forEach(id -> currencies.add(ReadableMoney.SECTION + id));
        assertThat(currencies).isNotEmpty();

        List<String> orphans = new ArrayList<>();
        for (String path : pathsIn(ENGLISH)) {
            if (keys.contains(path) || namedInWindows.contains(path) || underANamedTile(namedInWindows, path)) {
                continue;
            }
            if (LIBRARY_BLOCKS.stream().anyMatch(path::startsWith)) {
                continue;
            }
            if (currencies.contains(path)) {
                continue;
            }
            orphans.add(path);
        }

        assertThat(orphans)
                .describedAs("A line at a path nothing names is a line no player will ever be shown. It is"
                        + " usually a block pasted one level too deep. Give it a key, name it from a window"
                        + " as @<path>, or take it out of every language.")
                .isEmpty();
    }

    @Test
    @DisplayName("the catalogue really was read, so a clean pass means there are none rather than nothing read")
    void thecatalogueWasRead() throws IOException {
        assertThat(pathsIn(ENGLISH))
                .describedAs("this plugin has words, so a walk over its catalogue that finds no path is a"
                        + " broken walk rather than a clean catalogue")
                .hasSizeGreaterThan(50);
    }

    /**
     * Whether a window names the tile this line belongs to.
     *
     * <p>A window names a whole tile, {@code @menu.gallery.row}, and the catalogue writes its lines
     * underneath: a title, a crumb, and one line per fact the tile draws. None of those is named anywhere
     * on its own, and all of them are read.
     *
     * <p>A prefix and not a parent: {@code menu.gallery} is not enough to cover {@code menu.gallery.row},
     * because no window names it, which is exactly how a block pasted one level too deep is caught.
     */
    private static boolean underANamedTile(Set<String> named, String path) {
        return named.stream().anyMatch(tile -> path.startsWith(tile + ".") || standsFor(tile, path));
    }

    /**
     * Whether a tile named with a placeholder in its key stands for this line.
     *
     * <p>A tile whose block is decided per row is named {@code @menu.flags.%flag_state%}, and the blocks it can
     * be are read as surely as a block written out. The same rule {@code EveryKeyIsReadTest} holds: the
     * placeholder stands for one segment and never for a dot, so a name cannot cover a subtree it does not
     * mean. Without it the flags window's three blocks read as dead the day they were written.
     */
    private static boolean standsFor(String name, String path) {
        if (name.indexOf('%') < 0) {
            return false;
        }
        StringBuilder pattern = new StringBuilder();
        for (String piece : name.split("%[^%]*%", -1)) {
            if (pattern.length() > 0) {
                pattern.append("[^.]+");
            }
            pattern.append(java.util.regex.Pattern.quote(piece));
        }
        return path.matches(pattern + "\\..*");
    }

    /** Every leaf of the file, as a dotted path. */
    private static List<String> pathsIn(Path file) throws IOException {
        ConfigurationNode root =
                HoconConfigurationLoader.builder().path(file).build().load();
        List<String> found = new ArrayList<>();
        collect(root, "", found);
        return found;
    }

    private static void collect(ConfigurationNode node, String prefix, List<String> into) {
        if (node.isMap()) {
            for (var child : node.childrenMap().entrySet()) {
                String name = String.valueOf(child.getKey());
                collect(child.getValue(), prefix.isEmpty() ? name : prefix + "." + name, into);
            }
            return;
        }
        if (!prefix.isEmpty()) {
            into.add(prefix);
        }
    }

    /**
     * Every {@code @path} any shipped file outside {@code messages/} names.
     *
     * <p>Read the same way {@code EveryKeyIsReadTest} reads it, comments included. A window a plugin ships
     * commented out is still a window an operator uncomments, and the words for it have to exist before
     * they take the hashes off.
     */
    private static Set<String> namesInResources() throws IOException {
        Set<String> named = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(RESOURCES)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                if (file.startsWith(RESOURCES.resolve("messages"))) {
                    continue;
                }
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    collectNames(line, named);
                }
            }
        }
        return named;
    }

    private static void collectNames(String line, Set<String> into) {
        int at = line.indexOf('@');
        while (at >= 0) {
            int end = at + 1;
            while (end < line.length() && isNamePart(line.charAt(end))) {
                end++;
            }
            if (end > at + 1) {
                into.add(line.substring(at + 1, end));
            }
            at = line.indexOf('@', end);
        }
    }

    private static boolean isNamePart(char c) {
        return (c >= 'a' && c <= 'z')
                || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9')
                || c == '.'
                || c == '-'
                || c == '_'
                || c == '%';
    }
}
