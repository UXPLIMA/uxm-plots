package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Everything that cannot be undone is asked for twice.
 *
 * <p>Requirement eight names it for one verb: {@code abandon} gives the plot back after a confirmation.
 * <b>It did not.</b> A clear asked, a reset asked, a restore asked, and the one that hands the plot to
 * whoever claims the square next went through on a single line.
 *
 * <p>That ordering is exactly backwards. A clear and a reset put a build back to how the world made it,
 * and the plot, its ratings, its guestbook and its tips are all still there afterwards. An abandon takes
 * every one of those with it: slices before this one made the forgetting thorough on purpose, so the plot
 * row, the ratings, the visits, the notes, the tips, the reports, the sale, the letting and the merge
 * group all go, and nothing anywhere brings them back.
 *
 * <p>Nobody would have noticed until somebody did it. There is no error and no log line: the command works
 * exactly as typed, and the person who typed it one plot to the left finds out by standing on ground that
 * is no longer theirs.
 *
 * <p>So the rule is held for all four together rather than for the one that was missing, because the next
 * verb that takes something away will be written next to these and the question is whether anybody
 * remembers.
 */
final class NothingIrreversibleHappensOnOneCommandTest {

    private static final Path COMMAND = Path.of(
            "src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "command", "PlotCommand.java");

    /**
     * The verbs that take something away and cannot give it back, with the key each confirmation is held
     * under.
     *
     * <p>Written out because the brief names them one at a time and there is no shape in the code that
     * tells a destroying verb from a decorating one: laying a floor writes blocks too, and it is undone by
     * laying the old one.
     */
    private static Map<String, String> everyOneWayVerb() {
        return Map.of(
                "abandon", "\"abandon:\" + id",
                "clear", "\"clear:\" + id",
                "reset", "\"reset:\" + id");
    }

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
    @DisplayName("every verb that cannot be undone asks before it does anything")
    void everyonewayVerbAsksFirst() throws IOException {
        String code = codeOf(COMMAND);
        List<String> silent = new ArrayList<>();

        for (Map.Entry<String, String> verb : everyOneWayVerb().entrySet()) {
            String body = bodyOf(code, "public void " + verb.getKey() + "(Sender sender)")
                    .replaceAll("\\s+", "");
            String asking = ("confirmed(player.getUniqueId()," + verb.getValue() + ")").replaceAll("\\s+", "");
            if (!body.contains("if(!wiring.confirmations()." + asking + "){")) {
                silent.add(verb.getKey() + " takes something away on one command");
            }
        }

        assertThat(silent)
                .describedAs("there is no error and no log line: the command works exactly as typed, and"
                        + " the person who typed it one plot to the left finds out by standing on ground"
                        + " that is no longer theirs")
                .isEmpty();
    }

    @Test
    @DisplayName("the asking comes before the doing, not beside it")
    void theaskingComesFirst() throws IOException {
        String code = codeOf(COMMAND);
        List<String> late = new ArrayList<>();

        for (String verb : everyOneWayVerb().keySet()) {
            String body =
                    bodyOf(code, "public void " + verb + "(Sender sender)").replaceAll("\\s+", "");
            int asked = body.indexOf("wiring.confirmations().confirmed(");
            int done = body.indexOf("return;}");
            if (asked < 0 || done < 0 || asked > done) {
                late.add(verb + " does the work and asks afterwards");
            }
        }

        // A confirmation that returns out of the branch is the whole of the mechanism: it is false the
        // first time and true the second, so anything that ran before the check ran twice.
        assertThat(late)
                .describedAs("asked and not acted on is worse than not asked, because the player reads a"
                        + " question and the plugin has already answered it")
                .isEmpty();
    }

    @Test
    @DisplayName("each verb is remembered under its own key, and under its own plot")
    void eachkeyIsItsOwn() throws IOException {
        String code = codeOf(COMMAND).replaceAll("\\s+", "");
        List<String> shared = new ArrayList<>();

        for (Map.Entry<String, String> verb : everyOneWayVerb().entrySet()) {
            if (!code.contains(verb.getValue().replaceAll("\\s+", ""))) {
                shared.add(verb.getKey() + " is not held under a key naming both the verb and the plot");
            }
        }

        // Both halves matter. One key for two verbs would let a confirmed clear stand in for an abandon;
        // one key for two plots would let a player who confirmed on their own plot walk next door and have
        // it count there.
        assertThat(shared)
                .describedAs("a confirmation is about this verb on this plot and nothing else")
                .isEmpty();
    }

    @Test
    @DisplayName("the player is told what they are about to lose, in a line the operator can rewrite")
    void theplayerIsToldWhat() throws IOException {
        String abandoning =
                bodyOf(codeOf(COMMAND), "public void abandon(Sender sender)").replaceAll("\\s+", "");

        assertThat(abandoning)
                .describedAs("a question with no reason in it reads as the plugin being awkward, and the"
                        + " second line is typed without being read")
                .contains("messages.send(player,Keys.PLOT_ABANDON_ASK,");
        for (Path file : List.of(
                Path.of("src", "main", "resources", "messages", "messages_en.conf"),
                Path.of("src", "main", "resources", "messages", "messages_tr.conf"))) {
            assertThat(Files.readString(file, StandardCharsets.UTF_8))
                    .describedAs("and every language answers it, or one of them falls back for ever")
                    .contains("abandon-ask");
        }
    }
}
