package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.uxplima.plots.application.message.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * A line in a language file names only the words the code gives it.
 *
 * <p>A tag nothing fills is drawn as it is written: a player reads {@code <name>} where a name should be. Across
 * the estate a live sweep found exactly that, a colour tile asking for a name the window gives as
 * {@code colour_name} and a level-up line asking for a value its moment never gave. Here every line agreed on
 * the day this was written, by care alone, and a translator's one wrong word would undo it for one language
 * and nobody reading the English would see it.
 *
 * <p>Two rules. A line names no tag its key's default does not, apart from the theme's styles: the default is
 * what the code is written against, and the send sites give exactly what it names. And every language names
 * the same tags as English for the same key, which covers the window lines that no key in the code carries.
 */
final class EveryLineNamesOnlyWhatItIsGivenTest {

    private static final Path MESSAGES = Path.of("src", "main", "resources", "messages");

    private static final Path THEME = Path.of("src", "main", "resources", "theme.conf");

    /** A tag, which is its name: {@code <plot>}, {@code <value>}, {@code <tag:'PLOTS'>}. */
    private static final Pattern TAG = Pattern.compile("<([a-z_][a-z0-9_]*)");

    /**
     * The tags no send site gives, because the text layer answers them for every line.
     *
     * <p>The theme's own names are read from its file; these are the library's framing tags and MiniMessage's
     * own, which a line may use anywhere.
     */
    private static final Set<String> ALWAYS = Set.of(
            "tag",
            "etag",
            "h",
            "b",
            "i",
            "u",
            "st",
            "obf",
            "reset",
            "br",
            "newline",
            "lang",
            "click",
            "hover",
            "gradient",
            "rainbow",
            "color",
            "colour",
            "font",
            "insertion",
            "key",
            "transition",
            "shadow");

    @Test
    @DisplayName("no line names a word its key's default does not, so the code gives every word a line asks for")
    void noLineAsksForAWordItIsNotGiven() throws IOException {
        Set<String> styles = styles();
        List<String> asking = new ArrayList<>();
        for (Path file : catalogues()) {
            Map<String, String> lines = linesIn(file);
            for (Keys key : Keys.values()) {
                String line = lines.get(key.path());
                if (line == null) {
                    continue;
                }
                Set<String> extra = tagsIn(line, styles);
                extra.removeAll(tagsIn(key.defaultTemplate(), styles));
                if (!extra.isEmpty()) {
                    asking.add(file.getFileName() + " " + key.path() + " asks for " + extra);
                }
            }
        }

        assertThat(asking)
                .describedAs("a tag nothing fills is drawn as written, and the player reads the tag")
                .isEmpty();
    }

    @Test
    @DisplayName("every language names the same words as English for the same line")
    void everyLanguageNamesTheSameWords() throws IOException {
        Set<String> styles = styles();
        Map<String, String> english = linesIn(MESSAGES.resolve("messages_en.conf"));
        List<String> apart = new ArrayList<>();
        for (Path file : catalogues()) {
            Map<String, String> lines = linesIn(file);
            english.forEach((path, line) -> {
                String there = lines.get(path);
                if (there != null && !tagsIn(there, styles).equals(tagsIn(line, styles))) {
                    apart.add(file.getFileName() + " " + path + " names " + tagsIn(there, styles)
                            + " where English names " + tagsIn(line, styles));
                }
            });
        }

        assertThat(english)
                .describedAs("the English file was read, so a clean pass is not an empty one")
                .isNotEmpty();
        assertThat(apart)
                .describedAs("one wrong word in a translation draws a raw tag for that language only, where"
                        + " nobody reading the English will ever see it")
                .isEmpty();
    }

    private static Set<String> tagsIn(String line, Set<String> styles) {
        Set<String> found = new LinkedHashSet<>();
        Matcher tag = TAG.matcher(line);
        while (tag.find()) {
            if (!styles.contains(tag.group(1))) {
                found.add(tag.group(1));
            }
        }
        return found;
    }

    /** The theme's names and the tags every line may use. */
    private static Set<String> styles() throws ConfigurateException {
        Set<String> names = new LinkedHashSet<>(ALWAYS);
        linesIn(THEME).keySet().forEach(path -> names.add(path.substring(path.lastIndexOf('.') + 1)));
        return names;
    }

    private static List<Path> catalogues() throws IOException {
        try (Stream<Path> files = Files.list(MESSAGES)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".conf"))
                    .sorted()
                    .toList();
        }
    }

    /** Every leaf of a file and what it says, by the path a key writes. */
    private static Map<String, String> linesIn(Path file) throws ConfigurateException {
        Map<String, String> found = new LinkedHashMap<>();
        collect(HoconConfigurationLoader.builder().path(file).build().load(), "", found);
        return found;
    }

    private static void collect(ConfigurationNode node, String prefix, Map<String, String> into) {
        if (node.isMap()) {
            node.childrenMap()
                    .forEach((key, child) ->
                            collect(child, prefix.isEmpty() ? String.valueOf(key) : prefix + "." + key, into));
            return;
        }
        if (!prefix.isEmpty()) {
            into.put(prefix, String.valueOf(node.raw()));
        }
    }
}
