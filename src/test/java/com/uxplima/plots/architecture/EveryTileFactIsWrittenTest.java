package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

    /** One tile a shipped file writes, and whether it was written in a comment that teaches one. */
    private record Tile(String file, String key, List<String> facts, boolean taught) {}

    @Test
    @DisplayName("every fact of every shipped tile has its label and value in every language")
    void everyFactIsWritten() throws IOException {
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, ConfigurationNode> language : languages().entrySet()) {
            for (Tile tile : tiles()) {
                for (String block : blocksOf(tile, language.getValue())) {
                    for (String fact : tile.facts()) {
                        for (String half : List.of("label", "value")) {
                            String path = block + "." + fact + "." + half;
                            if (node(language.getValue(), path).virtual()) {
                                missing.add(language.getKey() + ": " + path + where(tile));
                            }
                        }
                    }
                }
            }
        }

        assertThat(missing)
                .describedAs("a fact line the catalogue does not hold is drawn as its own path")
                .isEmpty();
    }

    @Test
    @DisplayName("every shipped tile names a block with a title in every language")
    void everyTileHasATitle() throws IOException {
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, ConfigurationNode> language : languages().entrySet()) {
            for (Tile tile : tiles()) {
                List<String> blocks = blocksOf(tile, language.getValue());
                if (blocks.isEmpty()) {
                    missing.add(language.getKey() + ": " + tile.key() + " names no block" + where(tile));
                }
                for (String block : blocks) {
                    if (node(language.getValue(), block + ".title").virtual()) {
                        missing.add(language.getKey() + ": " + block + ".title" + where(tile));
                    }
                }
            }
        }

        // The library draws the title whatever else the tile says, so a block without one is a tile whose
        // first line is its own path. A tile key with a placeholder in it is held to every block it can be,
        // and to there being at least one: a pattern that matches nothing is a tile drawn as a path every time.
        assertThat(missing)
                .describedAs("a tile's title is the one line the library always draws")
                .isEmpty();
    }

    @Test
    @DisplayName("the scan reads the comments that teach a tile, not only the tiles that ship")
    void theTeachingIsRead() throws IOException {
        // A header that teaches an operator to write a tile is copied more often than any shipped one. The
        // uxm-setups sweep found two such examples naming facts that never existed, in auction and shop.
        assertThat(tiles()).anyMatch(Tile::taught);
        assertThat(tiles()).anyMatch(tile -> !tile.taught());
    }

    /** The blocks a tile can draw: its key, or every block a key with a placeholder in it matches. */
    private static List<String> blocksOf(Tile tile, ConfigurationNode catalogue) {
        if (tile.key().indexOf('%') < 0) {
            return List.of(tile.key());
        }
        StringBuilder pattern = new StringBuilder();
        for (String piece : tile.key().split("%[^%]*%", -1)) {
            if (pattern.length() > 0) {
                pattern.append("[^.]+");
            }
            pattern.append(Pattern.quote(piece));
        }
        Pattern whole = Pattern.compile(pattern.toString());
        List<String> found = new ArrayList<>();
        blocks(catalogue, "", found);
        return found.stream().filter(block -> whole.matcher(block).matches()).toList();
    }

    /** Every block of the catalogue, as the dotted path a tile would name it by. */
    private static void blocks(ConfigurationNode node, String prefix, List<String> into) {
        if (!node.isMap()) {
            return;
        }
        if (!prefix.isEmpty()) {
            into.add(prefix);
        }
        node.childrenMap()
                .forEach(
                        (name, child) -> blocks(child, prefix.isEmpty() ? name.toString() : prefix + "." + name, into));
    }

    private static ConfigurationNode node(ConfigurationNode root, String path) {
        return root.node((Object[]) path.split("\\.", -1));
    }

    private static String where(Tile tile) {
        return " (" + tile.file() + (tile.taught() ? ", in a comment" : "") + ")";
    }

    private static Map<String, ConfigurationNode> languages() throws IOException {
        Map<String, ConfigurationNode> found = new java.util.LinkedHashMap<>();
        try (Stream<Path> files = Files.list(MESSAGES)) {
            for (Path language : files.filter(path -> path.toString().endsWith(".conf"))
                    .sorted()
                    .toList()) {
                found.put(
                        language.getFileName().toString(),
                        HoconConfigurationLoader.builder()
                                .path(language)
                                .build()
                                .load());
            }
        }
        return found;
    }

    /**
     * Every tile the shipped windows write, and every one their headers teach.
     *
     * <p>The library's grammar, word for word: after the key, a word starting with a dash leaves a block out,
     * one starting {@code action:} names the closing line, one starting {@code state:} is a fact drawn as a
     * state, and every other word is a fact.
     */
    private static List<Tile> tiles() throws IOException {
        List<Tile> found = new ArrayList<>();
        try (Stream<Path> files = Files.list(MENUS)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".conf"))
                    .sorted()
                    .toList()) {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    boolean taught = line.strip().startsWith("#");
                    Matcher tile = TILE.matcher(line);
                    while (tile.find()) {
                        List<String> facts = new ArrayList<>();
                        for (String word :
                                Splitter.on(SPACES).omitEmptyStrings().split(tile.group(2))) {
                            if (word.startsWith("-") || word.startsWith("action:")) {
                                continue;
                            }
                            facts.add(word.startsWith("state:") ? word.split(":", -1)[1] : word);
                        }
                        found.add(new Tile(file.getFileName().toString(), tile.group(1), facts, taught));
                    }
                }
            }
        }
        return found;
    }
}
