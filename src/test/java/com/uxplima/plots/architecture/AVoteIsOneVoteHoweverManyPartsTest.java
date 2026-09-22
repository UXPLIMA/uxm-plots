package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A vote in parts is still one vote, and no part of it is this plugin's to name.
 *
 * <p>Two rules, and both of them are things this market gets wrong the day it adds categories.
 *
 * <p><b>One opinion in three parts becomes three rows, and three rows become three votes.</b> The average
 * is then an average of parts rather than of people, one friend counts three times, and a plot with one
 * enthusiastic visitor outranks a plot forty people walked round. Nothing about that looks wrong: the number
 * is plausible, the votes column says three, and the person who wrote it counted rows because rows were what
 * they had. So the aggregate counts ratings and asks each one what it is worth, and a rating answers with
 * one number however many parts it holds.
 *
 * <p><b>And the part nobody scored is averaged as a zero.</b> A plot with four categories where everybody
 * has scored three of them reads a star lower than it is, and the day an operator adds a category every plot
 * on the server drops. Each part is divided by the votes on that part.
 *
 * <p><b>No category is named here.</b> Build, detail and theme are the brief's examples and they are
 * examples: what a build is judged on is a decision about a server, and a plugin that shipped three of them
 * would have made it. The shipped file names none, which is also what makes a vote one number by default.
 */
final class AVoteIsOneVoteHoweverManyPartsTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** Where the counting happens. */
    private static final Path SCORE = MAIN.resolve(Path.of("domain", "PlotScore.java"));

    /** What one vote is worth. */
    private static final Path RATING = MAIN.resolve(Path.of("domain", "Rating.java"));

    /** What an operator writes. */
    private static final Path CONFIG = Path.of("src", "main", "resources", "config.conf");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method's body. An assertion about a loop reads the loop, not the file it is in. */
    private static String bodyOf(String code, String signature) {
        String tight = code.replaceAll("\\s+", "");
        int at = tight.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "the guard is looking for '%s' and it is not there any more, so it guards"
                                + " nothing. Point it at the method this was renamed to",
                        signature)
                .isNotNegative();
        // The first brace at or after the signature, not after it. A signature that ends in its own
        // opening brace, which a compact constructor does, would otherwise hand back the body of
        // whatever statement came first inside it.
        int open = tight.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < tight.length(); index++) {
            char character = tight.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return tight.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    @Test
    @DisplayName("the count walks people and never their parts")
    void thecountWalksPeople() throws IOException {
        String body = bodyOf(codeOf(SCORE), "publicstaticPlotScoreof(Collection<Rating>");

        assertThat(body)
                .describedAs("the loop is over ratings, and each one adds one to the count. A loop over"
                        + " parts would put a plausible number in a column nobody can check")
                .contains("for(Ratingrating:ratings)")
                .contains("votes++;");

        int counted = body.indexOf("votes++;");
        int parts = body.indexOf("rating.byCategory()");

        assertThat(parts)
                .describedAs("the parts are read, otherwise there are no per part averages at all")
                .isGreaterThan(counted);
        assertThat(body.substring(counted, parts))
                .describedAs("and what the vote is worth is asked of the vote, once. Summing the parts"
                        + " here instead is the same defect with the loop in the right place")
                .contains("total+=rating.score();");
    }

    @Test
    @DisplayName("each part is divided by the votes on that part, not by the votes on the plot")
    void eachPartHasItsOwnDivisor() throws IOException {
        String body = bodyOf(codeOf(SCORE), "publicstaticPlotScoreof(Collection<Rating>");

        assertThat(body)
                .describedAs("dividing by the votes on the plot reads every unscored part as a zero, and"
                        + " the day an operator adds a category every plot on the server drops a star")
                .contains("partVotes.merge(part,1,Integer::sum);")
                .contains("sum/partVotes.getOrDefault(part,1)");
        assertThat(body.replace("sum/partVotes.getOrDefault(part,1)", ""))
                .describedAs("and nothing divides a part by the plot's own vote count")
                .doesNotContain("/votes");
    }

    @Test
    @DisplayName("a vote whose whole disagrees with its parts cannot be built")
    void thewholeAndThePartsCannotDisagree() throws IOException {
        String body = bodyOf(codeOf(RATING), "publicRating{");

        assertThat(body)
                .describedAs("one number in the gallery and another on the plot is the kind of wrong that"
                        + " nobody ever notices, so the record refuses to exist in that state")
                .contains("roundedMean(byCategory)")
                .contains("thrownewIllegalArgumentException");
    }

    @Test
    @DisplayName("this plugin names no category, and the shipped file names none either")
    void nocategoryIsOurs() throws IOException {
        String shipped = Files.readString(CONFIG, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");

        assertThat(shipped)
                .describedAs("what a build is judged on is a decision about a server. Shipping three names"
                        + " would be this plugin making it, and an empty list is also what makes a vote"
                        + " one number on every server that has not decided")
                .contains("categories = []");
        assertThat(codeOf(MAIN.resolve(Path.of("application", "RatePlot.java"))))
                .describedAs("and the parts come off the rules rather than out of a list held here")
                .contains("rules.categories()");
    }
}
