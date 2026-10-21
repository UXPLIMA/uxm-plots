package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A click on a board line goes to the build that line was drawn with, never to whoever holds that place
 * when the click arrives.
 *
 * <p>The two read identically in code and are the same thing almost always. A board is rebuilt on a timer,
 * so for most of every minute the third line and the third place are the same build. They stop being the
 * same in exactly the moment that matters: a board that has just moved, on a server busy enough to move it,
 * which is the server where somebody is standing in front of the sign.
 *
 * <p>What happens then is that a player clicks a name they can read and arrives somewhere else. There is no
 * error, nothing in a log, and no way for them to describe it: they would have to have remembered the name
 * and looked at the sign again afterwards. It would be reported, if it were ever reported, as the teleport
 * being random.
 *
 * <p>So the plot is remembered when the line is drawn and the click reads that. This fence exists because
 * the wrong version is shorter, reads better, and needs no field.
 */
final class AClickGoesToTheBuildYouClickedTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The boards standing in the world. */
    private static final Path SIGNS = MAIN.resolve(Path.of("adapter", "inbound", "BoardSigns.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method's body, cut out by counting braces. An assertion about a method reads that method. */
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
    @DisplayName("the click reads the build the line was drawn with, and asks the board nothing")
    void theclickReadsWhatWasDrawn() throws IOException {
        String body = bodyOf(codeOf(SIGNS), "privatevoidclicked(");

        assertThat(body)
                .describedAs("the plot this line was drawn with, held on the line itself. Anything else"
                        + " here is a lookup at click time, and a lookup at click time is the defect")
                .contains("drawnFrom")
                .contains("takeThemThere.accept(");
        assertThat(body)
                .describedAs("asking the board again is the whole of the mistake: by the time a click"
                        + " arrives, third place may be somebody else")
                .doesNotContain("boards.top(")
                .doesNotContain("boards.at(");
    }

    @Test
    @DisplayName("the build is remembered every time the line is drawn, not only when it is first hung")
    void thebuildIsRememberedOnEveryDraw() throws IOException {
        String body = bodyOf(codeOf(SIGNS), "privatevoidshow(");

        assertThat(body)
                .describedAs("a line that kept the build it was first hung with would be worse than a"
                        + " lookup: it would send everybody to whoever was top when the server started")
                .contains("this.drawnFrom=plot;");
    }

    @Test
    @DisplayName("nothing else in the plugin turns a board place into a teleport")
    void oneplaceTurnsALineIntoAJourney() throws IOException {
        String menu = codeOf(MAIN.resolve(Path.of("adapter", "inbound", "gui", "BoardMenu.java")));

        assertThat(menu)
                .describedAs("the window has the same choice to make and makes it the same way: the row"
                        + " the click carries, never the place it sat in")
                .contains("context.entry(BoardRow.class)")
                .doesNotContain("boards.top(kind).get(");
    }

    @Test
    @DisplayName("the lines really are drawn and really are clickable")
    void thelinesAreReallyClickable() throws IOException {
        String code = codeOf(SIGNS);

        assertThat(code)
                .describedAs("if this went, every test above would pass by there being no board in the"
                        + " world to click at all")
                .contains("setClickBox(")
                .contains("clicks.register(")
                .contains("boards.top(post.board())");
    }
}
