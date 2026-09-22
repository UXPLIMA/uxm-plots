package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every key a shipped window names is one the catalogue answers.
 *
 * <p>A window names no words of its own. It writes {@code @menu.gallery.title} and the catalogue holds
 * the words, and the two live in different files. Name a key nobody wrote and the engine draws the key
 * itself on the tile: a player reads a dotted path in a window that otherwise looks finished, and nothing
 * in the log says why.
 *
 * <p>Ten windows and two editor layouts here, which is the largest surface in the estate for it.
 *
 * <p>A name covers the keys beneath it, because a tile that names a block reads the lines under that
 * block. {@code @menu.gallery.row} is answered by {@code menu.gallery.row.name} without the exact path
 * being written anywhere, which is how every tile in this estate is drawn.
 *
 * <p>Only what a layout writes between quotes is read, which is where a window names a key. A comment
 * counts, because a commented tile is one an operator uncomments. Prose does not: a header saying every
 * label resolves through {@code @keys} names no key.
 *
 * <p>A name with a placeholder in it is skipped. A tile whose block is chosen when it is drawn is written
 * {@code @menu.sort.%state%}, and what it stands for is decided at that moment; {@code EveryKeyIsReadTest}
 * reads those from the other side.
 *
 * <p>Only English is read. The other catalogues are held to English's exact key set by
 * {@code EveryLanguageAnswersEveryKeyTest}, so a key answered here is answered in every language or that
 * test fails first.
 */
final class EveryWindowKeyIsWrittenTest {

    /** Everything an operator may rewrite that can name a key. */
    private static final List<Path> LAYOUTS =
            List.of(Path.of("src", "main", "resources", "menus"), Path.of("src", "main", "resources", "editors"));

    private static final Path CATALOGUE = Path.of("src", "main", "resources", "messages", "messages_en.conf");

    /** One quoted value of a layout, which is the only place a window names a key. */
    private static final Pattern QUOTED = Pattern.compile("\"([^\"]*)\"");

    /** One key inside such a value: an at sign and the path after it. */
    private static final Pattern NAMED = Pattern.compile("@([a-z0-9][a-z0-9._%-]*)");

    @Test
    @DisplayName("every key the shipped windows name is one the catalogue answers")
    void everywindowKeyIsWritten() throws ConfigurateException {
        Set<String> written = catalogueKeys();
        List<String> unanswered = new ArrayList<>();

        for (String named : keysTheWindowsName()) {
            if (named.contains("%")) {
                continue;
            }
            boolean answered = written.contains(named) || written.stream().anyMatch(key -> key.startsWith(named + "."));
            if (!answered) {
                unanswered.add(named);
            }
        }

        assertThat(unanswered)
                .describedAs("a window names a key nobody wrote, so the engine draws the key itself on a"
                        + " tile and the player reads a dotted path. Write the line, or fix the name.")
                .isEmpty();
    }

    @Test
    @DisplayName("both sides are read, so this cannot pass by finding nothing")
    void bothsidesAreRead() throws ConfigurateException {
        assertThat(keysTheWindowsName())
                .describedAs("ten windows that name no key between them is a broken read")
                .hasSizeGreaterThan(10);
        assertThat(catalogueKeys())
                .describedAs("an English catalogue with no keys in it is a broken read")
                .isNotEmpty();
    }

    /** Every key the layouts name, comments included: a commented tile is one an operator uncomments. */
    private static Set<String> keysTheWindowsName() {
        Set<String> named = new LinkedHashSet<>();
        for (Path folder : LAYOUTS) {
            for (Path file : under(folder)) {
                Matcher value = QUOTED.matcher(read(file));
                while (value.find()) {
                    Matcher found = NAMED.matcher(value.group(1));
                    while (found.find()) {
                        named.add(found.group(1));
                    }
                }
            }
        }
        return named;
    }

    /** Every path the English catalogue holds, flattened the way a window writes one. */
    private static Set<String> catalogueKeys() throws ConfigurateException {
        Set<String> keys = new LinkedHashSet<>();
        collect(HoconConfigurationLoader.builder().path(CATALOGUE).build().load(), "", keys);
        return keys;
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

    private static List<Path> under(Path root) {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".conf"))
                    .sorted()
                    .toList();
        } catch (IOException unreadable) {
            throw new UncheckedIOException("could not walk " + root, unreadable);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            throw new UncheckedIOException("could not read " + file, unreadable);
        }
    }
}
