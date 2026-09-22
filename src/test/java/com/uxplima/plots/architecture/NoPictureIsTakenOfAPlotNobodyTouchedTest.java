package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The timer photographs what somebody built on, and nothing else.
 *
 * <p>Requirement twenty six wants three ways to take a picture: the owner, a timer, and the plugin before
 * it writes over a plot. The timer is the one with a bad version that looks exactly like a good one.
 *
 * <p>The bad version photographs every plot. On a server with four thousand plots it reads every block of
 * every one of them on a timer, writes four thousand files, and all but a handful are byte for byte the
 * file written the sweep before. It costs the whole server's disk and the whole server's ticks and buys
 * nothing, and it is the obvious way to write this: a list of plots already exists and walking it is one
 * line. Nobody would call it a defect either, because it does take snapshots.
 *
 * <p>So the sweep reads a set that a block listener fills, and taking a plot out of that set is what makes
 * a picture happen once. The three pieces this holds are the three that make it true: the sweep asks the
 * set and never the plot store for a list, the set forgets what it hands over, and the set is not filled
 * at all while the timer is off.
 *
 * <p>The listener is the fourth. It is the only one in this plugin at {@code MONITOR}, because it is the
 * only one that decides nothing: a plot recorded because somebody tried to place a block they were refused
 * would be a plot photographed for a build that never went down.
 */
final class NoPictureIsTakenOfAPlotNobodyTouchedTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path SWEEP = MAIN.resolve(Path.of("adapter", "inbound", "ScheduledSnapshots.java"));

    private static final Path SET = MAIN.resolve(Path.of("adapter", "inbound", "ChangedPlots.java"));

    private static final Path LISTENER =
            MAIN.resolve(Path.of("adapter", "inbound", "listener", "PlotChangeListener.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces, so a question is asked where it runs. */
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

    @Test
    @DisplayName("the sweep asks what was built on and never the store for a list of plots")
    void thesweepAsksWhatChanged() throws IOException {
        String code = codeOf(SWEEP).replaceAll("\\s+", "");

        assertThat(code)
                .describedAs("walking every plot is one line and it does take snapshots, which is why"
                        + " nobody would call it a defect. It reads every block of every plot on a timer"
                        + " and writes files identical to the ones before them")
                .contains("changed.take(")
                .doesNotContain("plots.all(")
                .doesNotContain("worlds.all(");
    }

    @Test
    @DisplayName("what a sweep takes is forgotten, so nothing is photographed twice for one build")
    void whatWasTakenIsForgotten() throws IOException {
        String body = bodyOf(codeOf(SET), "List<PlotId> take(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("a plot left in the set is a plot read block by block on every sweep for as"
                        + " long as the server runs, writing the same file every time")
                .contains("waiting.remove()");
    }

    @Test
    @DisplayName("nothing is remembered at all while the timer is off")
    void nothingIsRememberedWhileOff() throws IOException {
        String body = bodyOf(codeOf(SET), "void changed(").replaceAll("\\s+", "");

        assertThat(body.indexOf("wanted.getAsBoolean()"))
                .describedAs("an operator who wants none of this pays no memory for it, and a set that"
                        + " grew for weeks with nobody draining it would be a leak on a server that had"
                        + " asked for nothing")
                .isNotNegative()
                .isLessThan(body.indexOf("since.add("));
    }

    @Test
    @DisplayName("the recorder watches and decides nothing, which is what MONITOR is for")
    void therecorderOnlyWatches() throws IOException {
        String code = codeOf(LISTENER);

        assertThat(code.split("EventPriority\\.MONITOR", -1).length - 1)
                .describedAs("every other listener here is at LOW and decides something. This one wants"
                        + " to know what happened, so it runs after everything that could stop it")
                .isEqualTo(2);
        assertThat(code.split("ignoreCancelled = true", -1).length - 1)
                .describedAs("a plot recorded because somebody tried to place a block they were refused"
                        + " is a plot photographed for a build that never went down")
                .isEqualTo(2);
        assertThat(code).doesNotContain("setCancelled");
    }
}
