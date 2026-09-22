package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The hall of fame is the one window that outlives everything it is about.
 *
 * <p>Requirement sixty four: it lists every past contest, its winners and its builds, and takes a player
 * to a viewing copy. Three clauses, and each one names a thing the server has already thrown away.
 *
 * <p><b>Every past contest.</b> A contest is a file, and an operator deletes a file the week after the
 * contest ends, because it is over. A hall that read the contest's name out of {@code contests/} would
 * then show a year of blank rows, or drop them, and either way the server's own history would be a
 * function of which files somebody had tidied up. So the archive carries the name it was run under, and
 * this window reads the archive and nothing else.
 *
 * <p><b>Its builds.</b> The plot a build stood on is ordinary ground. It gets reset, sold, merged, given
 * away and built on again, and none of that is a defect: it is the plot doing its job. The kept copy is
 * what won, and it is a file rather than a place.
 *
 * <p><b>A viewing copy.</b> This is the clause a later simplification would take back, and it would look
 * like a cleanup while doing it. The window has two clicks on purpose: one puts the kept build up on a
 * viewing plot, the other walks to where it stood and says plainly that the ground has moved on. Merging
 * them into "go to the plot" removes the only thing that shows what actually won, and every row still
 * clicks, so nothing would look broken.
 */
final class TheHallRemembersWhatTheServerForgotTest {

    private static final Path SOURCE = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path MENU = SOURCE.resolve(Path.of("adapter", "inbound", "gui", "HallOfFameMenu.java"));

    private static final Path WORDS = SOURCE.resolve(Path.of("adapter", "outbound", "HallWords.java"));

    private static final Path WINDOW = Path.of("src", "main", "resources", "menus", "hall.conf");

    /** What a row has to be able to say, which is the requirement's own list. */
    private static final List<String> WORDSAROWNEEDS =
            List.of("hall_contest", "hall_place", "hall_winner", "hall_builders", "hall_plot");

    /** Every way this plugin reads a contest out of its file, which the hall may not do. */
    private static final List<String> THELIVEFILES = List.of("ContestFiles", "ContestSpec", "contests::");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("it reads the archive and never the contest files, so deleting a file deletes no history")
    void thehallReadsTheArchive() throws IOException {
        String menu = codeOf(MENU);

        assertThat(menu)
                .describedAs("the hall is the archive's window. Anything else it read would be a source"
                        + " that can go away while the history it describes cannot.")
                .contains("BrowseArchive");
        for (String live : THELIVEFILES) {
            assertThat(menu)
                    .describedAs(
                            "the hall names %s. An operator deletes a contest file the week after"
                                    + " the contest ends, and requirement sixty four says every past contest is"
                                    + " here, not every one whose file somebody kept.",
                            live)
                    .doesNotContain(live);
        }
    }

    @Test
    @DisplayName("a row can say which contest, which place, who won and what they built")
    void arowSaysWhoWonWhat() throws IOException {
        String words = codeOf(WORDS);

        for (String word : WORDSAROWNEEDS) {
            assertThat(words)
                    .describedAs("a hall with no %s is a list of rows that cannot say what they are", word)
                    .contains(word);
        }
    }

    @Test
    @DisplayName("one click puts the kept build up and the other goes to the ground, and they stay two")
    void theviewingCopyIsItsOwnClick() throws IOException {
        String menu = codeOf(MENU);

        // The viewing copy reaches the thing that puts a build up. Walking to the plot instead would be
        // showing whatever stands there now and calling it the winner.
        int view = menu.indexOf("private void view(");
        int visit = menu.indexOf("private void visit(");
        assertThat(view).describedAs("the hall has no view action").isNotNegative();
        assertThat(visit).describedAs("the hall has no visit action").isNotNegative();

        String viewing = menu.substring(view, menu.indexOf("\n    }", view));
        String visiting = menu.substring(visit, menu.indexOf("\n    }", visit));

        assertThat(viewing)
                .describedAs("the viewing copy has to be put up. A click that travelled instead would"
                        + " show whatever stands on that plot today and call it the winner.")
                .contains("viewing.show");
        assertThat(viewing).doesNotContain("travel.goToPlot");
        assertThat(visiting)
                .describedAs("the other click is the ground, and it is the one that has to check whether"
                        + " the plot is still held before walking anybody into it")
                .contains("travel.goToPlot");
    }

    @Test
    @DisplayName("the window we ship offers both, so an operator does not have to discover the second one")
    void theshippedWindowOffersBoth() throws IOException {
        String window = Files.readString(WINDOW, StandardCharsets.UTF_8);

        assertThat(window)
                .describedAs("a shipped hall that only walks to the ground is a hall whose viewing copy"
                        + " exists in our source and nowhere an operator would find it")
                .contains("plots:hall-view")
                .contains("plots:hall-visit");
    }
}
