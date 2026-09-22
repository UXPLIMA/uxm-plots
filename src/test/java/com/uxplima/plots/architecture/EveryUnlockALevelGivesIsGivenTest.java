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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every unlock a level offers is one somebody is actually given.
 *
 * <p>Requirement seventy five says a level unlocks what the operator wrote: more plots, more merges,
 * catalogue entries, flags the world otherwise locks. Two of those are tables in {@code levels.conf} and
 * both were read into memory correctly. <b>One of them was handed to nobody.</b> The merge cap was a flat
 * number from the main configuration, the same for a player at level one and a player at level ten, and
 * {@code extraMergesAt} computed the right answer for a caller that did not exist.
 *
 * <p>The two halves are one line apart in the reader, they are documented together in the shipped file, and
 * an operator writing {@code extra-merges = 5} on a rung got nothing and no warning. <b>Nothing looked
 * wrong anywhere:</b> the file parsed, the number was right, and a plugin that had been asked a question
 * nobody put to it cannot say so.
 *
 * <p>So the list of unlocks is read out of the reader rather than written here. A third table added
 * tomorrow is demanded on the day it is read, and the demand is the one that matters: not that it exists,
 * but that the composition root hands it to something.
 */
final class EveryUnlockALevelGivesIsGivenTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path LEVELS = MAIN.resolve(Path.of("adapter", "outbound", "LevelFile.java"));

    private static final Path ROOT = MAIN.resolve(Path.of("bootstrap", "PluginModule.java"));

    private static final Path MERGES = MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotMerges.java"));

    private static final Path FILE = Path.of("src", "main", "resources", "levels.conf");

    /**
     * A table the reader pulls out of the file.
     *
     * <p>Both shapes, because there are two now: {@code unlocks(root, "extra-merges")} reads an amount and
     * {@code granted(root, "flags")} reads a list. Matching only the first would have let the two that
     * arrived with the lists in through the gap the first two came in through, which is the whole joke.
     */
    private static final Pattern TABLE = Pattern.compile("(?:unlocks|granted)\\(root,\\s*\"([a-z-]+)\"\\)");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** The reader a table is asked through: {@code extra-merges} becomes {@code extraMergesAt}. */
    private static String asMethod(String table) {
        String[] parts = table.split("-", -1);
        StringBuilder name = new StringBuilder(parts[0]);
        for (int part = 1; part < parts.length; part++) {
            name.append(Character.toUpperCase(parts[part].charAt(0))).append(parts[part].substring(1));
        }
        return name.append("At(").toString();
    }

    /** Every unlock table there is, read off the reader rather than listed here. */
    private static List<String> everyTable() throws IOException {
        List<String> found = new ArrayList<>();
        Matcher table = TABLE.matcher(codeOf(LEVELS));
        while (table.find()) {
            found.add(table.group(1));
        }
        assertThat(found)
                .describedAs(
                        "a reader that finds no table would let every test below pass by having" + " nothing to demand")
                .contains("extra-plots", "extra-merges", "catalogue", "flags");
        return found;
    }

    @Test
    @DisplayName("every unlock table is read back out by a method of its own")
    void everyTableHasAReader() throws IOException {
        String levels = codeOf(LEVELS);
        List<String> unread = new ArrayList<>();

        for (String table : everyTable()) {
            if (!levels.contains(asMethod(table))) {
                unread.add(table);
            }
        }

        assertThat(unread)
                .describedAs("a table parsed into a map nothing can ask about is a table an operator"
                        + " writes and nobody reads")
                .isEmpty();
    }

    @Test
    @DisplayName("every unlock reaches somebody, which is the half that was missing")
    void everyUnlockIsHandedOver() throws IOException {
        String root = codeOf(ROOT);
        List<String> ungiven = new ArrayList<>();

        for (String table : everyTable()) {
            if (!root.contains(asMethod(table))) {
                ungiven.add(table);
            }
        }

        assertThat(ungiven)
                .describedAs("the file parses, the number is right, and nothing looks wrong anywhere. A"
                        + " plugin that has been asked a question nobody put to it cannot say so")
                .isEmpty();
    }

    @Test
    @DisplayName("every unlock table is explained in the file an operator writes")
    void everyTableIsWrittenDown() throws IOException {
        String shipped = Files.readString(FILE, StandardCharsets.UTF_8);
        List<String> hidden = new ArrayList<>();

        for (String table : everyTable()) {
            if (!shipped.contains(table)) {
                hidden.add(table);
            }
        }

        assertThat(hidden)
                .describedAs("an unlock an operator cannot find is an unlock they do not have")
                .isEmpty();
    }

    @Test
    @DisplayName("the merge cap is asked per player, not once for everybody")
    void themergeCapIsPerPlayer() throws IOException {
        String merges = codeOf(MERGES).replaceAll("\\s+", "");

        assertThat(merges)
                .describedAs("a flat number is the same for a player at level one and a player at level"
                        + " ten, which is the shape the unlock was invisible behind")
                .contains("most.applyAsInt(owner.getUniqueId())")
                .doesNotContain("most.getAsInt()");
    }
}
