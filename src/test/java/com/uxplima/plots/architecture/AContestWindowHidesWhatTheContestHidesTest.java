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
 * The contest window is another way to read a rule, never a way round one.
 *
 * <p>Requirement eighty five names the windows a Bedrock player has to get as a form and the contest is on
 * that list. It was chat: a header, a line per contest, and four more commands to learn before any of it
 * could be acted on. A player on a phone read a wall of text.
 *
 * <p>A contest keeps two things back, and both are rules rather than decoration. <b>A theme hidden until
 * building opens</b> is the difference between a contest people prepare for and one they turn up to.
 * <b>A builder hidden until the result</b> is what stops a vote being cast for a name. The chat obeys
 * both. A window built beside it is the obvious place for them to be forgotten, because each is one line
 * of a tile and nothing about a tile says it is sensitive.
 *
 * <p>So the window asks the contest rather than the record: {@code themeAt} and {@code namesTheBuilderAt}
 * take the clock and answer for the moment somebody is looking. A window that read the field would show
 * the theme of a contest that has not started.
 *
 * <p>The standing is refused here the same way it is refused in the chat, and for the reason the chat
 * gives: the order of the list names the builders on a contest that is keeping them back, so hiding the
 * names and showing the order hides nothing.
 */
final class AContestWindowHidesWhatTheContestHidesTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path WINDOW_CODE = MAIN.resolve(Path.of("adapter", "inbound", "gui", "ContestMenu.java"));

    private static final Path WINDOW_FILE = Path.of("src", "main", "resources", "menus", "contest.conf");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces. */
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
    @DisplayName("the window asks the contest what may be read now, never the field")
    void thewindowAsksTheClock() throws IOException {
        String code = codeOf(WINDOW_CODE);

        assertThat(code)
                .describedAs("a theme is kept back until building opens on the contests that want it, and"
                        + " a window reading the field would show it to everybody the day it is announced")
                .contains("contest.themeAt(clock.instant())")
                .doesNotContain("ContestSpec::theme");
        assertThat(bodyOf(code, "private void standing(MenuActionContext context)"))
                .describedAs("and a standing is refused where the contest hides its builders, because the"
                        + " order of the list names them anyway")
                .contains("which.namesTheBuilderAt(clock.instant())")
                .contains("Keys.CONTEST_STANDING_HIDDEN");
    }

    @Test
    @DisplayName("the phase is worked out on every draw rather than when the window opened")
    void thephaseIsRead() throws IOException {
        String code = codeOf(WINDOW_CODE);

        // A contest moves from taking entries to building while somebody is looking at the window. A
        // phase captured on open would leave a button up that refuses everybody who presses it.
        assertThat(bodyOf(code, "private ContestPhase phaseOf(MenuContext context)"))
                .describedAs("the clock on every draw, or the window tells somebody they may still enter"
                        + " a contest that closed while they were reading it")
                .contains("contest.phaseAt(clock.instant())");
    }

    @Test
    @DisplayName("entering is a command the window names, not a button that refuses")
    void enteringIsNamed() throws IOException {
        String code = codeOf(WINDOW_CODE);
        String file = Files.readString(WINDOW_FILE, StandardCharsets.UTF_8);

        assertThat(bodyOf(code, "private void howToEnter(MenuActionContext context)"))
                .describedAs("entering depends on the build somebody is standing in, so a button pressed"
                        + " from wherever they happen to be would refuse almost everybody. The window"
                        + " closes and names the command, which teaches them the one they use next time")
                .contains("viewer.closeInventory()")
                .contains("Keys.CONTEST_CARD_HOW_TO_ENTER");
        assertThat(file)
                .describedAs("and the tile that names it is drawn only on a contest taking entries, because"
                        + " telling somebody how to enter one that closed an hour ago is worse than"
                        + " saying nothing")
                .contains("view = [\"plots:contest-accepting\"]");
    }

    @Test
    @DisplayName("every window this plugin ships is a file an operator can rewrite")
    void everywindowIsAFile() throws IOException {
        List<String> drawn = new ArrayList<>();
        try (Stream<Path> walking = Files.walk(MAIN.resolve(Path.of("adapter", "inbound", "gui")))) {
            for (Path file : walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                String code = codeOf(file);
                java.util.regex.Matcher named = java.util.regex.Pattern.compile(
                                "public static final String MENU = \"(\\w+)\";")
                        .matcher(code);
                while (named.find()) {
                    if (!Files.exists(Path.of("src", "main", "resources", "menus", named.group(1) + ".conf"))) {
                        drawn.add(file.getFileName() + " opens '" + named.group(1) + "' and no file ships it");
                    }
                }
            }
        }

        // Read off the tree rather than listed, so the window somebody adds next month is covered on the
        // day they add it. Two were added this week and neither would have been.
        assertThat(drawn)
                .describedAs("every menu is a file the operator can rewrite, and a window the code names"
                        + " with nothing under menus/ is one nobody can move, recolour or switch off")
                .isEmpty();
    }
}
