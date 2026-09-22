package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The server's own filter reads a note before it is written, and what it hands back is what is kept.
 *
 * <p>Requirement forty four asks for a word filter <b>hook</b>, which is a different thing from the word
 * list beside it. The list is the operator writing down words they will not have and it was already here.
 * The hook is for the filter they already run: every server of any size has one, it knows things this
 * plugin never will, and somebody whose job it is keeps it up to date.
 *
 * <p>This is the canon's second answer written out: one plugin publishes a thing and another reads it if it
 * happens to be there, through a service registration, never a dependency and never a load order. Nothing
 * in the hook knows a word. It is the mechanism and never the game.
 *
 * <p><b>The defect this exists for is one line long and both lines compile.</b> Ask the filter, then write
 * what the visitor typed. The filter is called, an operator watching a log sees it called, a refusal still
 * refuses, and cleaning silently does nothing at all: the rude word is in the book and the filter reported
 * that it took it out. The only way to tell the two apart is to read which variable went into the note.
 *
 * <p>The order matters too, and in the direction that is easy to get backwards. The filter is asked before
 * the operator's own list. Asked after it, a filter could never clean anything, because the note would
 * already have been refused for the word the filter was about to take out.
 */
final class AFilteredNoteIsTheOneThatIsKeptTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path BOOK = MAIN.resolve(Path.of("application", "Guestbook.java"));

    private static final Path HOOK = MAIN.resolve(Path.of("application", "port", "NoteFilter.java"));

    private static final Path LOOKUP = MAIN.resolve(Path.of("adapter", "outbound", "NoteFilters.java"));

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
    @DisplayName("what is kept is what the filter handed back, and never what was typed")
    void whatIsKeptIsWhatCameBack() throws IOException {
        String sign = bodyOf(codeOf(BOOK), "Outcome sign(").replaceAll("\\s+", "");

        int asked = sign.indexOf("filter.get().passed(written)");
        assertThat(asked)
                .describedAs("the filter is asked about what the visitor typed, which is the only thing"
                        + " there is to ask about")
                .isNotNegative();
        assertThat(sign)
                .describedAs("ask the filter and then write what was typed: the filter is called, a log"
                        + " shows it called, a refusal still refuses, and cleaning silently does nothing."
                        + " The rude word is in the book and the filter reported taking it out")
                .contains("NoteText.of(allowed.get(),")
                .doesNotContain("NoteText.of(written,");
    }

    @Test
    @DisplayName("the filter is asked before the operator's own list of words")
    void thefilterIsAskedFirst() throws IOException {
        String sign = bodyOf(codeOf(BOOK), "Outcome sign(").replaceAll("\\s+", "");

        assertThat(sign.indexOf("filter.get().passed("))
                .describedAs("asked after the list, a filter could never clean anything: the note would"
                        + " already have been refused for the word it was about to take out")
                .isNotNegative()
                .isLessThan(sign.indexOf("NoteText.of("));
    }

    @Test
    @DisplayName("a note held back is a note nothing wrote down")
    void arefusalWritesNothing() throws IOException {
        String sign = bodyOf(codeOf(BOOK), "Outcome sign(").replaceAll("\\s+", "");

        assertThat(sign.indexOf("returnnewOutcome.HeldBack()"))
                .describedAs("a note refused and stored is a note the owner reads anyway, and the visitor"
                        + " who was told no is the only person who does not know it is there")
                .isNotNegative()
                .isLessThan(sign.indexOf("notes.save("));
    }

    @Test
    @DisplayName("the hook is the mechanism and never the game: nothing in it knows a word")
    void thehookKnowsNoWords() throws IOException {
        String code = codeOf(HOOK);

        assertThat(code.replaceAll("\"[^\"]*\"", ""))
                .describedAs("a plot plugin shipping its own opinion of language would be a second filter"
                        + " disagreeing with the first, and the one people notice is whichever lets"
                        + " something through")
                .isEqualTo(code);
    }

    @Test
    @DisplayName("the hook is looked up fresh, so a filter that arrives later is still found")
    void thehookIsLookedUpFresh() throws IOException {
        String code = codeOf(LOOKUP);

        assertThat(code)
                .describedAs("held instead of looked up, a filtering plugin that enables after this one"
                        + " is never found, and one that is reloaded leaves this holding a class from a"
                        + " jar that has been closed")
                .contains("getServicesManager().getRegistration(")
                .doesNotContain("private NoteFilter ")
                .doesNotContain("private final NoteFilter ");
    }
}
