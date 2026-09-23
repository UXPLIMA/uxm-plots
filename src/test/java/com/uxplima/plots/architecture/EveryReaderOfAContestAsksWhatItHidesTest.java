package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What a contest keeps back is decided once and asked by everybody who draws it.
 *
 * <p>Requirements fifty two and fifty five are the two things a contest may keep back: its theme until
 * building opens, and the builder's name until the result. {@code ContestSpec} answers both, off its own
 * clock, and the answers are proved next to it. This is the other half, and it is the half that rots.
 *
 * <p>A rule like this is never broken by somebody disagreeing with it. It is broken by a new place to
 * read a contest. The chat list asks, the window asks, the channel announcement asks; the fourth one,
 * written next year by somebody adding a scoreboard or a Discord embed, reads the field because the field
 * is right there and reads exactly like the answer. Nothing about that looks wrong until a contest that
 * hid its theme is announced with the theme in it.
 *
 * <p>So the raw field is not read anywhere outside the contest itself. There is exactly one way to ask,
 * and anybody who finds it finds the rule with it.
 *
 * <p>The builder's name is the same rule one step further along, because naming somebody is a lookup
 * rather than a field: the command that lists entries holds the answer in a variable and passes it to the
 * one place that turns an entry into a name, and that place refuses without it.
 */
final class EveryReaderOfAContestAsksWhatItHidesTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path SPEC = MAIN.resolve(Path.of("domain", "contest", "ContestSpec.java"));

    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "command", "ContestCommand.java"));

    private static final Path WINDOW = MAIN.resolve(Path.of("adapter", "inbound", "gui", "ContestMenu.java"));

    private static final Path WATCH = MAIN.resolve(Path.of("adapter", "inbound", "ContestWatch.java"));

    /**
     * A read of the raw theme.
     *
     * <p>The one thing in this tree that legitimately answers to {@code theme()} and is not a contest is
     * the look of a window, so that one is spelt out rather than kept on a list of exceptions: a list
     * grows an entry every time somebody wants one, and the entry nobody argued about is the one that
     * lets a theme through.
     */
    private static final Pattern RAW_THEME = Pattern.compile("(?<!styler\\(\\))\\.theme\\(\\)");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces. */
    private static String bodyOf(String code, String signature) {
        int at = code.indexOf(signature);
        assertThat(at)
                .describedAs("there is no method matching '%s' any more, so this guard reads nothing", signature)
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
                    return code.substring(open, index + 1).replaceAll("\\s+", "");
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    @Test
    @DisplayName("nothing outside the contest reads the theme as a field")
    void nothingReadsTheThemeRaw() throws IOException {
        List<String> raw = new ArrayList<>();
        try (Stream<Path> walking = Files.walk(MAIN)) {
            for (Path file :
                    walking.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(SPEC)) {
                    continue;
                }
                if (RAW_THEME.matcher(codeOf(file)).find()) {
                    raw.add(file.getFileName().toString());
                }
            }
        }

        // The field reads exactly like the answer, which is the whole of why this happens. There is one
        // way to ask and anybody who finds it finds the rule with it.
        assertThat(raw)
                .describedAs("a contest that kept its theme back until building is a contest people turn"
                        + " up to rather than one they prepared a week for, and one reader that took the"
                        + " field is the whole of the difference")
                .isEmpty();
    }

    @Test
    @DisplayName("the contest itself lets the theme go only while it is announced, and only if asked")
    void thespecIsTheOnePlaceThatDecides() throws IOException {
        String deciding = bodyOf(codeOf(SPEC), "public String themeAt(Instant now)");

        assertThat(deciding)
                .describedAs("keeping a theme back on a contest that never asked for it is the plugin"
                        + " deciding how somebody else's contest is run")
                .contains("if(!hideThemeUntilBuilding){returntheme;}")
                .contains("ContestPhase.ANNOUNCED");
    }

    @Test
    @DisplayName("naming a builder is refused without the contest's answer in hand")
    void thebuilderIsNamedOnlyPastTheQuestion() throws IOException {
        String naming = bodyOf(codeOf(COMMAND), "private String who(ContestEntry entry, boolean named");

        // The refusal says that the builder is kept back, in the reader's words, rather than writing nothing; what
        // it must never do is reach the builders before it has the contest's answer.
        int refused = naming.indexOf("if(!named){");
        assertThat(refused)
                .describedAs("the one place that turns an entry into a name has to refuse without the"
                        + " answer, or the answer is advice")
                .isNotNegative()
                .isLessThan(naming.indexOf("entry.builders()"));
        assertThat(naming.substring(refused, naming.indexOf('}', refused)))
                .describedAs("and the whole refusal, return and all, reads no builder and no name")
                .contains("return")
                .doesNotContain("builders")
                .doesNotContain("names");
    }

    @Test
    @DisplayName("every place that draws a contest to somebody asks it")
    void everydrawerAsks() throws IOException {
        assertThat(codeOf(COMMAND))
                .describedAs("the chat list is one of the four ways a contest reaches a player")
                .contains("namesTheBuilderAt(");
        assertThat(codeOf(WINDOW))
                .describedAs("and the window is another, drawn from the same file the operator wrote")
                .contains("namesTheBuilderAt(");
        assertThat(codeOf(WATCH))
                .describedAs("the channel announcement names no builder at all, which is the third way"
                        + " and the one nobody can see going wrong until it is in a Discord channel")
                .doesNotContain("builders()");
    }
}
