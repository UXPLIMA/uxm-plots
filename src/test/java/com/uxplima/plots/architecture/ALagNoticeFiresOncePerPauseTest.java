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
 * A plot switched off for running too fast is said once, when it is switched off.
 *
 * <p>The thing being guarded against is not silence. It is the opposite: a lag machine is, by definition,
 * a redstone clock firing hundreds of events a second, and every one of those events arrives at the
 * limiter while the plot is already paused. A notice written where it looks natural, beside the refusal,
 * fires on every one of them.
 *
 * <p>What that produces is this plugin sending hundreds of chat lines a second to the owner and to every
 * staff member online, about a machine that is already switched off. The protection becomes worse than the
 * thing it protects against, and the first thing an operator does is turn the protection off.
 *
 * <p>It would pass every test anybody thinks to write. "A plot over the rate is switched off" is true. "Its
 * owner is told" is true. Nothing about it is wrong except how many times.
 *
 * <p>So the notice sits after the pause is set, and every path that reaches an already paused plot has
 * returned before it.
 *
 * <p>Requirement nineteen: a plot whose redstone exceeds a rate over a window is switched off, its
 * owner is told, and a staff notice names the plot. All three are one moment, which is why they are
 * held together here rather than in three places that could drift apart.
 */
final class ALagNoticeFiresOncePerPauseTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** Where the rate is counted and the pause begins. */
    private static final Path LIMITER = MAIN.resolve(Path.of("adapter", "inbound", "RedstoneLimiter.java"));

    /** What says it out loud. */
    private static final Path NOTICES = MAIN.resolve(Path.of("adapter", "inbound", "LagNotices.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method's body. An assertion about where a call sits reads the method it sits in. */
    private static String bodyOf(String code, String signature) {
        String tight = code.replaceAll("\\s+", "");
        int at = tight.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "the guard is looking for '%s' and it is not there any more, so it guards"
                                + " nothing. Point it at the method this was renamed to",
                        signature)
                .isNotNegative();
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
    @DisplayName("the notice fires after the pause is set, which is the one moment a plot is switched off")
    void thenoticeFiresWhereThePauseBegins() throws IOException {
        String body = bodyOf(codeOf(LIMITER), "publicbooleanallow(");

        int paused = body.indexOf("window.pausedUntil=now.plus(");
        int said = body.indexOf("notice.accept(");

        assertThat(paused)
                .describedAs(
                        "the moment a plot is switched off, which is the only moment worth saying" + " anything about")
                .isNotNegative();
        assertThat(said).isNotNegative();
        assertThat(said)
                .describedAs("said before the pause begins is said on every event that reaches here,"
                        + " which on a lag machine is hundreds a second")
                .isGreaterThan(paused);
    }

    @Test
    @DisplayName("an event that arrives while the plot is already off has returned before the notice")
    void analreadyPausedPlotReturnsFirst() throws IOException {
        String body = bodyOf(codeOf(LIMITER), "publicbooleanallow(");

        int alreadyOff = body.indexOf("window.pausedUntil.isAfter(now)");
        int said = body.indexOf("notice.accept(");

        assertThat(alreadyOff).isNotNegative();
        assertThat(alreadyOff).isLessThan(said);
        assertThat(body.substring(alreadyOff, said))
                .describedAs("a lag machine fires hundreds of events a second into a plot that is already"
                        + " off. Every one of them has to leave before the notice, or the notice is the"
                        + " machine")
                .contains("returnfalse;");
    }

    @Test
    @DisplayName("one place says it, so there is no second notice with its own idea of how often")
    void oneplaceSaysIt() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(LIMITER)) {
                    continue;
                }
                if (codeOf(file).contains("notice.accept(")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("a second caller is a second answer to how often this is said, and the one"
                        + " nobody reads is the one that spams")
                .isEmpty();
    }

    @Test
    @DisplayName("the notice really names the plot, to the owner and to the staff")
    void thenoticeReallyNamesThePlot() throws IOException {
        String notices = codeOf(NOTICES);

        assertThat(notices)
                .describedAs("a line saying the server is lagging is a line staff can do nothing with; a"
                        + " line naming a plot is a line they can walk to")
                .contains("Keys.PLOT_REDSTONE_STAFF")
                .contains("Keys.PLOT_REDSTONE_PAUSED")
                .contains("Text.placeholder(\"plot\"")
                .contains("hasPermission(NODE)");
    }
}
