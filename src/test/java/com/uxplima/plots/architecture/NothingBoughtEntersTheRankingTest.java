package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The gallery's ranking cannot be bought, and it cannot even be reached from the part that is sold.
 *
 * <p>The brief says it in one sentence: a gallery that sells rank is a gallery nobody trusts. It is worth
 * saying why that is a fence rather than a policy. The damage is not that one build is one place higher.
 * It is that the moment a visitor suspects the top of the list was paid for, every build in the list is
 * worth less, including the ones that earned their place, and there is nothing a server can say afterwards
 * that gets the trust back.
 *
 * <p>And the request to blur it is always reasonable. Somebody paid, so surely they could be shown a
 * little higher; surely a sponsored build could break a tie; surely a pinned build could count as a visit.
 * Each of those is one line, and each of them is the end of the separation.
 *
 * <p>So the separation is structural and not a rule somebody remembers. {@link
 * com.uxplima.plots.application.BrowsePlots} does not know the rows exist: it is not given them, it does
 * not name them, and it has no way to ask for them. The rows are their own lists with their own store, and
 * the sort, filter and search buttons name the ranking's list and cannot reach them.
 *
 * <p>Requirement forty two: a pinned row the staff fills, a separate sponsored row a player pays for,
 * labelled, and never mixed with the merit ranking. The brief calls that separation a decision rather
 * than a detail, and the sentence quoted above is its own.
 */
final class NothingBoughtEntersTheRankingTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The ranking. */
    private static final Path RANKING = MAIN.resolve(Path.of("application", "BrowsePlots.java"));

    /** The two rows. */
    private static final Path ROWS = MAIN.resolve(Path.of("application", "FeaturePlots.java"));

    /** The window that draws all three. */
    private static final Path WINDOW = MAIN.resolve(Path.of("adapter", "inbound", "gui", "GalleryMenu.java"));

    /** The shipped window file, which is what an operator reads. */
    private static final Path FILE = Path.of("src", "main", "resources", "menus", "gallery.conf");

    /** Every word by which the ranking could learn that the rows exist. */
    private static final List<String> THE_ROWS =
            List.of("Featured", "Showcase", "FeaturePlots", "sponsor", "pinned", "featured");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("the ranking does not know the two rows exist")
    void theRankingKnowsNothingOfThem() throws IOException {
        String code = codeOf(RANKING);
        List<String> found = new ArrayList<>();

        for (String word : THE_ROWS) {
            if (code.contains(word)) {
                found.add(word);
            }
        }

        assertThat(found)
                .describedAs("a ranking that can name the paid row is a ranking one line away from reading"
                        + " it. The ask always sounds reasonable: they paid, so surely they could break a"
                        + " tie. That line is the end of the separation")
                .isEmpty();
    }

    @Test
    @DisplayName("the rows and the ranking are three lists and no two of them are the same")
    void theyAreSeparateLists() throws IOException {
        String window = codeOf(WINDOW);

        assertThat(window)
                .describedAs("each row is a list of its own, so nothing a sort or a filter button says can"
                        + " reach it: those buttons name the ranking's list")
                .contains("\"plots:gallery\"")
                .contains("\"plots:gallery-pinned\"")
                .contains("\"plots:gallery-sponsored\"");

        String file = Files.readString(FILE, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");

        assertThat(file)
                .describedAs("and the shipped window draws them from those three sources, so an operator"
                        + " reading their own file sees the separation too")
                .contains("source = \"plots:gallery\"")
                .contains("source = \"plots:gallery-pinned\"")
                .contains("source = \"plots:gallery-sponsored\"");
    }

    @Test
    @DisplayName("the sponsored row is labelled, on every tile in it")
    void thesponsoredRowIsLabelled() throws IOException {
        String file = Files.readString(FILE, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");
        Path english = Path.of("src", "main", "resources", "messages", "messages_en.conf");
        String words = Files.readString(english, StandardCharsets.UTF_8);

        assertThat(file)
                .describedAs("a label on the tile rather than a header above the row, because a header"
                        + " scrolls out of a Bedrock form and a tile does not")
                .contains("@menu.gallery.sponsored-row");
        assertThat(words.toLowerCase(Locale.ROOT))
                .describedAs("and the word has to be there, in the catalogue, for a reader to see")
                .contains("sponsored-row {")
                .contains("sponsored\"");
    }

    @Test
    @DisplayName("the paid row has no order anybody can buy their way to the top of")
    void thepaidRowHasNoTop() throws IOException {
        String rows = codeOf(ROWS);

        assertThat(rows)
                .describedAs("every order is a ranking to whoever is last in it. If this went, the row"
                        + " would have a top and the first person to notice would pay to be in it")
                .contains("shuffle(")
                .contains("Showcase.SPONSORED");
        assertThat(rows)
                .describedAs("and the shuffle takes its dice from outside, so its fairness can be proved"
                        + " rather than asserted")
                .contains("DoubleSupplier");
    }
}
