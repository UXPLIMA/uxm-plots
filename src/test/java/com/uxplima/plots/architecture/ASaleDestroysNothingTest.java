package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A sale moves a plot. An abandon forgets one. They look almost the same and they are opposites.
 *
 * <p>An abandon is right to forget: the ratings, the visits, the guestbook and the tips belong to what the
 * last owner built, and a plot going back on the market carrying somebody else's reputation would let
 * anybody claim a five star plot by waiting for one to lapse. {@code AbandonPlot} forgets all four on
 * purpose, and there is a test holding it there.
 *
 * <p>A sale is the other thing. Somebody paid for a build with a history and a following, and what they
 * bought is the history as much as the blocks. A sale written as an abandon and a claim, which is the
 * obvious way to reuse what is already there, hands them an empty square: no members, no bans, no
 * settings, no ratings, no book. None of it can be put back, and the buyer's money has gone.
 *
 * <p>So the sale path touches nothing but the plot row and the sign. Everything else is keyed to the plot
 * id and stays because nothing goes near it.
 *
 * <p>Requirement seventy: a sale transfers the plot, its members, its settings and its history. This is
 * that clause, and the abandon beside it is what makes it mean something.
 */
final class ASaleDestroysNothingTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path SELLING = MAIN.resolve(Path.of("application", "SellPlot.java"));

    private static final Path ABANDONING = MAIN.resolve(Path.of("application", "AbandonPlot.java"));

    /** What forgetting looks like. Any of it in the sale path is a buyer paying for an empty square. */
    private static final List<String> FORGETS =
            List.of("forget(", "ratings", "visits", "notes", "tips", "delete(", "clear(", "reset(");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("the sale path forgets nothing")
    void thesaleForgetsNothing() throws IOException {
        String code = codeOf(SELLING);
        List<String> found = new ArrayList<>();

        for (String forgetting : FORGETS) {
            if (code.contains(forgetting)) {
                found.add(forgetting);
            }
        }

        assertThat(found)
                .describedAs("a sale written as an abandon and a claim, which is the obvious way to reuse"
                        + " what is already there, hands the buyer an empty square: no members, no bans, no"
                        + " settings, no ratings, no book. None of it can be put back.")
                .isEmpty();
    }

    @Test
    @DisplayName("the sale writes the plot itself, so the build and everybody on it move with it")
    void thesaleMovesThePlot() throws IOException {
        assertThat(codeOf(SELLING))
                .describedAs("one call moves everything, because everything is on the plot or keyed to it")
                .contains("plot.ownedBy(buyer, clock.instant())")
                .contains("plots.save(sold)");
    }

    @Test
    @DisplayName("the abandon still forgets, because the two rules only mean something together")
    void theabandonStillForgets() throws IOException {
        // The two stores this test is about, named. Asking for `forget(` alone was what this did first,
        // and nine receivers in this plugin spell that verb: four of them are in the same method, so the
        // reputation could have stopped being forgotten with this still green.
        assertThat(codeOf(ABANDONING))
                .describedAs("if this stopped forgetting, a lapsed plot would go back on the market"
                        + " carrying the last owner's reputation, and anybody could claim a five star plot"
                        + " by waiting for one")
                .contains("ratings.forget(id)")
                .contains("visits.forget(id)");
    }

    /** Anything that takes a row away, whatever it is called: {@code x.remove(} or {@code x.delete(}. */
    private static final java.util.regex.Pattern TAKES_A_ROW_AWAY =
            java.util.regex.Pattern.compile("(\\w+)\\.(?:remove|delete|forget|clear)\\(");

    @Test
    @DisplayName("the only thing a sale takes away is the sign")
    void onlythesignGoes() throws IOException {
        String code = codeOf(SELLING);

        // The one removal a sale makes, and it is right: a sign is not part of a plot's history, it is a
        // thing its owner said this week, and leaving it up would sell the plot twice.
        assertThat(code).contains("sales.remove(id)");

        List<String> takenFrom = TAKES_A_ROW_AWAY
                .matcher(code)
                .results()
                .map(found -> found.group(1))
                .distinct()
                .toList();

        // Named rather than counted. A count says two and passes a file with one removal on the market and
        // one on the plots, which is the defect this exists to catch.
        assertThat(takenFrom)
                .describedAs("the market is the only store a sale takes anything out of. Anything else is"
                        + " the buyer paying for a square with its history torn off.")
                .containsExactly("sales");
    }
}
