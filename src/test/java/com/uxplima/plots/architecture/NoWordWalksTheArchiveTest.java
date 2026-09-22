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
 * A word a hologram writes is a map read, and never a walk.
 *
 * <p>The words this plugin answers are asked in the hottest place it has. A sign hangs over every plot near
 * every player and is redrawn on a timer; a scoreboard asks for a line several times a second, per player.
 * Every word in the vocabulary is answered once per line per draw, so a word that costs a walk costs that
 * walk that many times.
 *
 * <p>The archive is the one thing here that grows without limit. It is every build every contest has ever
 * kept, and nothing deletes from it on purpose, because a contest somebody won three years ago is the thing
 * an archive is for. A word that walked it would be fine on the day it was written, on a server with two
 * contests behind it, and would be the reason the server lags two years later. Nothing in between would
 * change, and nobody would connect the two.
 *
 * <p>So the walk happens once, on the boards' own timer, and everything that wants an honour reads a map.
 * This is the same rule the boards themselves are built on and it is here for the same reason: a sort in a
 * hot path is invisible until it is not.
 */
final class NoWordWalksTheArchiveTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The vocabulary every window, sign and scoreboard reads. */
    private static final Path WORDS = MAIN.resolve(Path.of("adapter", "outbound", "PlotWords.java"));

    /** The one walk. */
    private static final Path HONOURS = MAIN.resolve(Path.of("application", "PlotHonours.java"));

    /** Where the walk is driven from. */
    private static final Path MODULE = MAIN.resolve(Path.of("bootstrap", "PluginModule.java"));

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
    @DisplayName("the vocabulary never touches the archive")
    void thevocabularyNeverTouchesIt() throws IOException {
        String code = codeOf(WORDS);
        List<String> found = new ArrayList<>();

        for (String reaching : List.of("ArchiveRepository", "ArchivedBuild", "archive")) {
            if (code.contains(reaching)) {
                found.add(reaching);
            }
        }

        assertThat(found)
                .describedAs("a word is answered once per line per draw, for every plot near every player."
                        + " A walk over an archive that grows for ever, that many times, is fine on the"
                        + " day it is written and is the reason the server lags two years later")
                .isEmpty();
        assertThat(code).describedAs("it reads the map instead").contains("honours.of(card.id())");
    }

    @Test
    @DisplayName("reading an honour is a map read with no loop in it")
    void readingAnHonourIsAMapRead() throws IOException {
        String body = bodyOf(codeOf(HONOURS), "publicHonourof(");
        List<String> found = new ArrayList<>();

        for (String looping : List.of("for(", "while(", ".stream()", ".forEach(")) {
            if (body.contains(looping)) {
                found.add(looping);
            }
        }

        assertThat(found)
                .describedAs("this is what a hologram line calls. A loop here is the same defect moved one"
                        + " class along, and it would be harder to see")
                .isEmpty();
        assertThat(body).contains("won.getOrDefault(");
    }

    @Test
    @DisplayName("one place walks the archive for honours")
    void oneplaceWalksIt() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(HONOURS) || file.equals(MODULE)) {
                    continue;
                }
                String code = codeOf(file);
                if (code.contains("for (ArchivedBuild")
                        || code.contains("for (com.uxplima.plots.domain.contest.ArchivedBuild")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("a second walk is a second answer to what a plot has won, and the one nobody"
                        + " reads is the one that drifts. The hall of fame reads the archive a page at a"
                        + " time, which is a different question and not this one")
                .isEmpty();
    }

    @Test
    @DisplayName("the walk really happens, and before the boards that read it")
    void thewalkReallyHappens() throws IOException {
        String module = codeOf(MODULE).replaceAll("\\s+", "");

        assertThat(module)
                .describedAs("if this went, every test above would pass by every plot having won nothing,"
                        + " for ever, which looks exactly like a server where nobody has won anything")
                .contains("honoured.rebuild();");

        int walked = module.indexOf("honoured.rebuild();");
        int boards = module.indexOf("walls.rebuild();");

        assertThat(boards).isNotNegative();
        assertThat(walked)
                .describedAs("the honours first: the boards read them, so the other order would draw a"
                        + " board one refresh behind the words beside it")
                .isLessThan(boards);
    }
}
