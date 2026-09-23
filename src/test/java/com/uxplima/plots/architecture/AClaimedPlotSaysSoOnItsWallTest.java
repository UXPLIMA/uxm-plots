package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot that changes hands says so on its wall.
 *
 * <p>The top course of a plot's wall is the oldest signal this kind of server has. Somebody walks a road,
 * sees one wall in a different colour and knows where to stand before they type anything. Take it away and
 * finding a free plot means walking into each one and reading a sign.
 *
 * <p><b>The operation was written and nothing ever called it.</b> {@code PlotOperations.markClaimed}
 * carried a comment saying that a claim runs it, and no claim did: every wall on every server this plugin
 * has run kept the colour the generator laid down, in both directions, for as long as the method had
 * existed. There is no error for that and nothing in a log. It is the same silence a switch nothing reads
 * makes, and this plugin has now shipped that silence three times: a dead cross boundary switch, three
 * dead flags, and this.
 *
 * <p>So the check is not "the wall marker exists". It is that <b>every adapter that hands a plot over
 * calls it</b>, and the list of those adapters is read out of the source rather than written here, because
 * the fourth way to claim a plot is the one somebody will forget.
 */
final class AClaimedPlotSaysSoOnItsWallTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path ADAPTERS = MAIN.resolve("adapter");

    private static final Path MARKER = MAIN.resolve(Path.of("adapter", "inbound", "ClaimedWalls.java"));

    private static final Path OPERATIONS = MAIN.resolve(Path.of("adapter", "outbound", "work", "PlotOperations.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces. A body and never a file, so a question is asked where it runs. */
    private static String bodyOf(String code, String signature) {
        int at = code.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "there is no method matching '%s' any more, so this guard is reading"
                                + " something that is not there",
                        signature)
                .isNotNegative();
        int open = code.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    /** Every adapter that runs a claim or an abandon, found rather than listed. */
    private static List<Path> everyHandOver() throws IOException {
        List<Path> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(ADAPTERS)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                String code = codeOf(file).replaceAll("\\s+", "");
                if (code.contains("claim.run(") || code.contains("abandon.run(")) {
                    found.add(file);
                }
            }
        }
        assertThat(found)
                .describedAs("a reader that finds no hand over would let the test below pass by having"
                        + " nothing to demand, which is how a guard dies quietly")
                .hasSizeGreaterThanOrEqualTo(2);
        return found;
    }

    @Test
    @DisplayName("every adapter that hands a plot over repaints the wall")
    void everyHandOverRepaintsTheWall() throws IOException {
        List<String> silent = new ArrayList<>();

        for (Path file : everyHandOver()) {
            String code = codeOf(file).replaceAll("\\s+", "");
            if (!code.contains("walls.claimed(") && !code.contains("walls.released(")) {
                silent.add(file.getFileName().toString());
            }
        }

        assertThat(silent)
                .describedAs("a plot that changed hands and kept its old colour is a plot everybody walks"
                        + " past because it looks taken, or one everybody walks into because it looks"
                        + " free. Neither reads as a defect from inside the game, which is why this was"
                        + " true of every wall on every server for months")
                .isEmpty();
    }

    @Test
    @DisplayName("both directions are reached, because a wall that only ever goes one way is half a signal")
    void bothDirectionsAreReached() throws IOException {
        List<String> reached = new ArrayList<>();

        for (Path file : everyHandOver()) {
            String code = codeOf(file).replaceAll("\\s+", "");
            if (code.contains("walls.claimed(")) {
                reached.add("claimed");
            }
            if (code.contains("walls.released(")) {
                reached.add("released");
            }
        }

        assertThat(reached)
                .describedAs("a world that marks a claim and never unmarks it fills up with walls saying"
                        + " taken about plots nobody holds, and every one of them is a plot the next"
                        + " player does not try")
                .contains("claimed", "released");
    }

    @Test
    @DisplayName("the wall is repainted after the plot has actually gone, not before")
    void themarkFollowsTheHandOver() throws IOException {
        // The hand over is giveUp, which abandon calls once the plot's picture is written.
        String body = bodyOf(
                        codeOf(MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotPurchases.java"))),
                        "void giveUp(")
                .replaceAll("\\s+", "");

        assertThat(body.indexOf("abandon.run("))
                .describedAs("an abandon can refuse. A wall repainted before the row goes is a wall"
                        + " saying a plot is free while its owner is still standing on it")
                .isNotNegative()
                .isLessThan(body.indexOf("walls.released("));
    }

    @Test
    @DisplayName("the repaint is the top course and not the plot, or a claim would be a chunk rewrite")
    void themarkIsNotAPlotRewrite() throws IOException {
        String body =
                bodyOf(codeOf(OPERATIONS), "Optional<Integer> markClaimed(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("a few hundred blocks on a plot of half a million. Marking the wall with a"
                        + " whole plot plan would put every claim behind the queue that resets take")
                .contains("WallPlan.justTheTop(");
    }

    @Test
    @DisplayName("the marker really marks, so a clean pass is not two methods that do nothing")
    void themarkerReallyMarks() throws IOException {
        String code = codeOf(MARKER);
        String claimed = bodyOf(code, "void claimed(").replaceAll("\\s+", "");
        String released = bodyOf(code, "void released(").replaceAll("\\s+", "");
        String repaint = bodyOf(code, "void repaint(").replaceAll("\\s+", "");

        assertThat(claimed)
                .describedAs("taking a plot is the true direction, and a marker that passed the same"
                        + " value both ways would pass every test above")
                .contains("true");
        assertThat(released).contains("false");
        assertThat(repaint)
                .describedAs("and if this went, both directions would be reached and no block would"
                        + " change, which is the defect this whole guard exists for")
                .contains("operations.markClaimed(");
    }
}
