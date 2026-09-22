package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot whose owner has stopped coming is marked, and marking it is somebody's decision rather than a
 * deletion.
 *
 * <p>Requirement seventy eight, which is four clauses and reads like one. The plot is marked and not
 * taken. It appears on the staff list. The operator decides. An operator who wants the automatic release
 * turns it on, and a picture is taken first whatever they turned on.
 *
 * <p>Three of those four were written and the third was a chat list with no verb on it: a header, a line
 * per plot, and then nothing to press. The operator read a plot's id off the chat and went looking for a
 * command to type it into, and a member of staff on Bedrock read a wall of text they could not act on at
 * all. <b>Deciding is the clause, and a list you cannot decide from does not carry it.</b>
 *
 * <p>The order the switch is asked in is the half that rots. It has to be asked before anything is read on
 * the timer's path, so a server that leaves it off pays one call and no map walk. It has to not be asked
 * on the bench's path, because the switch says whether the plugin releases on its own and a member of
 * staff pressing a button is not the plugin doing anything on its own. A bench that asked it would be a
 * bench that works only on the servers that do not need one.
 *
 * <p>And both ways in take the same picture, because they are one path. Written twice they drift, and what
 * drifts is whichever half somebody forgot on the day: the guard counts one photograph and one abandon in
 * the file rather than trusting that the second caller found them.
 */
final class AMarkedPlotIsADecisionAndNotADeletionTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path RELEASE = MAIN.resolve(Path.of("adapter", "inbound", "PlotRelease.java"));

    private static final Path WINDOW = MAIN.resolve(Path.of("adapter", "inbound", "gui", "InactiveMenu.java"));

    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "command", "AdminCommand.java"));

    private static final Path RULES = MAIN.resolve(Path.of("domain", "expiry", "Dormancy.java"));

    private static final Path CONFIG = Path.of("src", "main", "resources", "config.conf");

    private static final Path FILE = Path.of("src", "main", "resources", "menus", "inactive.conf");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces, so a question is read where it is asked. */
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
    @DisplayName("the automatic release ships off, in the file and in the rules themselves")
    void theautomaticReleaseShipsOff() throws IOException {
        assertThat(Files.readString(CONFIG, StandardCharsets.UTF_8))
                .describedAs("a plugin that deletes a build because somebody was ill for a month is a"
                        + " plugin that gets uninstalled the first time it happens")
                .contains("release-automatically = false");

        // And the record's own default, because an operator who deletes the line is an operator who gets
        // whatever the code falls back to, and that is the value they never chose.
        assertThat(codeOf(RULES).replaceAll("\\s+", ""))
                .describedAs("the shipped file is one of the two answers. The other is what a file that"
                        + " does not name the switch falls back to.")
                .contains("newDormancy(Duration.ofDays(30),Duration.ofDays(90),Duration.ofHours(24),false)");
    }

    @Test
    @DisplayName("the timer asks the switch before it reads anything")
    void theswitchComesFirstOnTheTimer() throws IOException {
        String sweeping = bodyOf(codeOf(RELEASE), "public void sweep()");

        assertThat(sweeping.indexOf("rules.get().releaseAutomatically()"))
                .describedAs("a server that leaves the release off pays one call, and one that read the"
                        + " whole plot store first would pay a map walk a minute for nothing")
                .isNotNegative()
                .isLessThan(sweeping.indexOf("inactive.expired()"));
    }

    @Test
    @DisplayName("the bench does not ask the switch, because a decision is not the plugin deciding")
    void thebenchDoesNotAskTheSwitch() throws IOException {
        String byHand = bodyOf(codeOf(RELEASE), "public void byHand(");

        assertThat(byHand)
                .describedAs("the switch says whether the plugin releases on its own. A bench that asked it"
                        + " would work only on the servers that have already said they do not want one.")
                .doesNotContain("releaseAutomatically");
    }

    @Test
    @DisplayName("both ways in photograph the plot, because there is only one of each in the file")
    void bothWaysInTakeTheSamePicture() throws IOException {
        String source = codeOf(RELEASE);

        assertThat(source.split("snapshots\\.takeQuietly\\(", -1))
                .describedAs("two photographs in this file are two paths, and the second one is the one"
                        + " somebody writes without the wait")
                .hasSize(2);
        assertThat(source.split("abandon\\.run\\(", -1))
                .describedAs("and two abandons are two chances to take a plot that was never photographed")
                .hasSize(2);
        assertThat(bodyOf(source, "public void byHand(")).contains("release(dormant,world.get(),");
        assertThat(bodyOf(source, "public void sweep()")).contains("release(dormant,world.get(),");
    }

    @Test
    @DisplayName("a member of staff who is a player gets the window rather than the chat list")
    void thelistIsAWindow() throws IOException {
        String asked = bodyOf(codeOf(COMMAND), "public void inactive(Sender sender)");

        assertThat(asked.indexOf("inactiveWindow.accept("))
                .describedAs("requirement eighty five: a bench that is chat only is a bench no Bedrock"
                        + " member of staff can use, and typing a plot's id on a phone is not a workflow")
                .isNotNegative()
                .isLessThan(asked.indexOf("Keys.ADMIN_INACTIVE_HEADER"));

        assertThat(Files.readString(FILE, StandardCharsets.UTF_8))
                .describedAs("and the window is a file the operator rewrites, with both verbs on it")
                .contains("source = \"plots:inactive\"")
                .contains("plots:inactive-visit")
                .contains("plots:inactive-release");
    }

    @Test
    @DisplayName("releasing from the window is asked twice, and the asking comes first")
    void releasingIsAskedTwice() throws IOException {
        String giving = bodyOf(codeOf(WINDOW), "private void give(MenuActionContext context)");

        // The branch and what it does, not the question on its own. A break that asked the confirmation and
        // threw the answer away passed the first version of this guard: it called confirmed, it named the
        // plot, and it released on the first right click anyway. Asserting that a question is asked says
        // nothing about the answer, and the answer is the whole rule. The same hole, found the same way,
        // as the one the edit boundary guard carries.
        String asking = "if(!confirmations.confirmed(viewer.getUniqueId(),\"release:\"+dormant.plot().id())){";

        assertThat(giving)
                .describedAs("this hands the square to whoever claims it next with the ratings, the"
                        + " guestbook and the tips going with it, and the owner it is taken from is not"
                        + " here to be asked. The key names the plot, or a member of staff who agreed to"
                        + " release one row has agreed to release the next one they right click.")
                .contains(asking);
        assertThat(giving.indexOf("return;"))
                .describedAs("a first right click that asked and released anyway is a confirmation in"
                        + " name: the window says what goes with the plot and the plot has already gone")
                .isGreaterThan(giving.indexOf(asking))
                .isLessThan(giving.indexOf("release.byHand("));
    }

    @Test
    @DisplayName("nothing marked and nothing ever marked are two different tiles")
    void anEmptyListSaysWhichEmptyItIs() throws IOException {
        String window = codeOf(WINDOW);

        // The same slot and two different answers. A server working correctly and a server that will never
        // mark anything look identical from the outside, and an operator who cannot tell them apart reads
        // the first as the second and goes looking for a defect that is not there.
        assertThat(window)
                .describedAs("an empty list has two meanings and the window has to say which one it is")
                .contains("plots:inactive-empty")
                .contains("plots:inactive-off");
        assertThat(bodyOf(window, "public InactiveMenu("))
                .describedAs("and the switched off answer is read off the rules rather than off the list"
                        + " being empty, which is the thing it has to be told apart from")
                .contains("!this.inactive.get().isOn()");
    }
}
