package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.google.common.base.Splitter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every fact a shipped tile names has a label and a value in every language.
 *
 * <p>A tile line reads {@code tile:<colour> @<key> fact fact}, and the library draws each fact from two lines
 * of the catalogue, {@code <key>.<fact>.label} and {@code <key>.<fact>.value}. A line it cannot find is drawn
 * as its own path, so a missing pair is not a blank row: it is the words {@code menu.gallery.row.rating.label}
 * printed on a player's screen.
 *
 * <p>It was every tile in every window. The files' own headers said the right thing, a blank name and one lore
 * line whose every word after the key names a fact, and the windows below them did otherwise: names written as
 * tiles, the words {@code title}, {@code crumb}, {@code description} and {@code click} written as though they
 * chose the parts to draw, and facts written as one flat word with no value. The library draws the parts by
 * itself and reads each of those words as a fact, so 172 rows per language were paths. No guard read the
 * library's grammar; each one read the grammar the files assumed.
 */
final class EveryTileFactIsWrittenTest {

    private static final Path MENUS = Path.of("src", "main", "resources", "menus");
    private static final Path MESSAGES = Path.of("src", "main", "resources", "messages");

    /** One tile line: the key after the at sign, and the words after it. */
    private static final Pattern SPACES = Pattern.compile("\\s+");

    private static final Pattern TILE = Pattern.compile("\"tile:\\S+ @([a-z0-9.%_-]+)([^\"]*)\"");

    @Test
    @DisplayName("every fact of every shipped tile has its label and value in every language")
    void everyFactIsWritten() throws IOException {
        List<String> missing = new ArrayList<>();
        List<String> facts = facts();
        assertThat(facts)
                .describedAs("no tile fact was found, which is a pattern that stopped matching")
                .isNotEmpty();

        try (Stream<Path> languages = Files.list(MESSAGES)) {
            for (Path language :
                    languages.filter(path -> path.toString().endsWith(".conf")).toList()) {
                ConfigurationNode catalogue = HoconConfigurationLoader.builder()
                        .path(language)
                        .build()
                        .load();
                for (String fact : facts) {
                    for (String half : List.of("label", "value")) {
                        String path = fact + "." + half;
                        if (catalogue.node((Object[]) path.split("\\.", -1)).virtual()) {
                            missing.add(language.getFileName() + ": " + path);
                        }
                    }
                }
            }
        }

        assertThat(missing)
                .describedAs("a fact line the catalogue does not hold is drawn as its own path")
                .isEmpty();
    }

    /** Every {@code <key>.<fact>} the shipped tiles name, once each. */
    private static List<String> facts() throws IOException {
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.list(MENUS)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".conf")).toList()) {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    if (line.strip().startsWith("#")) {
                        continue;
                    }
                    Matcher tile = TILE.matcher(line);
                    while (tile.find()) {
                        for (String word :
                                Splitter.on(SPACES).omitEmptyStrings().split(tile.group(2))) {
                            if (word.isEmpty() || word.startsWith("-")) {
                                continue;
                            }
                            String name = word.startsWith("state:") ? word.split(":", -1)[1] : word;
                            String fact = tile.group(1) + "." + name;
                            if (!found.contains(fact)) {
                                found.add(fact);
                            }
                        }
                    }
                }
            }
        }
        return found;
    }
}
