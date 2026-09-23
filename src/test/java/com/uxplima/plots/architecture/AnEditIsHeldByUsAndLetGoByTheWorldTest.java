package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A world editor's edit is held inside what the player may build on, and a world may say it is not ours to
 * hold.
 *
 * <p>Requirement thirty: when WorldEdit or FastAsyncWorldEdit is present, uxmPlots guards the boundary. An
 * edit may not leave the area the player may build on, a player with no plot rights has no edit, the
 * refusal is our own effect list, and the bypass is a node. Requirement thirty one: a world may switch the
 * guard off, for a server that wants to run its own arrangement.
 *
 * <p>The two are one rule read from both ends, and the order is the whole of it. <b>The world's switch and
 * the bypass node are asked before anything about plots</b>, because both of them mean "this is not ours
 * to hold" and a plugin that checked the plot first would be deciding about ground it had already been
 * told to leave alone.
 *
 * <p>What makes the boundary worth guarding at all is the unclaimed case, which is the one that reads as a
 * detail. A player with an editor and no plot can select a hundred empty plots and fill them: not a grief
 * of somebody's build, but the whole of a world's free ground taken in one command, by somebody who never
 * claimed anything and never triggered a single block event this plugin listens to.
 *
 * <p>The refusal is ours and not the editor's, for the reason every refusal in this plugin is: an operator
 * who wants a thud and a red flash writes them, and a message the editor chose is a message they cannot
 * change.
 */
final class AnEditIsHeldByUsAndLetGoByTheWorldTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path BOUNDARY = MAIN.resolve(Path.of("adapter", "inbound", "EditBoundaries.java"));

    private static final Path REFUSALS = MAIN.resolve(Path.of("adapter", "inbound", "Refusals.java"));

    private static final Path SHIPPED = Path.of("src", "main", "resources", "worlds", "creative.conf");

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

    // The place is looked up through the same lookup every listener uses, so the road a merge opened is the
    // build's. The anchor names that call; what is asserted about its order is unchanged.
    @Test
    @DisplayName("a world that switched the guard off is not asked about plots at all")
    void theworldSwitchComesFirst() throws IOException {
        String deciding = bodyOf(codeOf(BOUNDARY), "public boolean mayChange(Edit edit, int x, int y, int z)")
                .replaceAll("\\s+", "");

        assertThat(deciding.indexOf("!world.guardEdits()"))
                .describedAs("a world whose operator runs their own arrangement is not ours to hold, and"
                        + " asking about its plots first would be deciding about ground we were told to"
                        + " leave alone")
                .isNotNegative()
                .isLessThan(deciding.indexOf("where.plotAt("));
    }

    @Test
    @DisplayName("the bypass is a node, asked before the plot is looked at")
    void thebypassComesSecond() throws IOException {
        String deciding = bodyOf(codeOf(BOUNDARY), "public boolean mayChange(Edit edit, int x, int y, int z)")
                .replaceAll("\\s+", "");

        assertThat(deciding.indexOf("edit.holds(PlotAccess.BYPASS)"))
                .describedAs("staff fixing a world are past this, and the node is the one the protection"
                        + " layer honours rather than a second one nobody would think to grant")
                .isNotNegative()
                .isLessThan(deciding.indexOf("where.plotAt("));
    }

    @Test
    @DisplayName("unclaimed ground is refused, which is the case that makes this worth guarding")
    void unclaimedIsRefused() throws IOException {
        String deciding = bodyOf(codeOf(BOUNDARY), "public boolean mayChange(Edit edit, int x, int y, int z)")
                .replaceAll("\\s+", "");

        // A player with an editor and no plot can select a hundred empty plots and fill them. Not a grief
        // of somebody's build: the whole of a world's free ground, in one command, by somebody who never
        // claimed anything and never fired a block event this plugin listens to.
        // The branch and what it answers, not the branch alone. A break that kept `if (plot == null)` and
        // returned true out of it passed the first version of this: asserting that a question is asked
        // says nothing about the answer, and the answer is the whole rule.
        assertThat(deciding)
                .describedAs(
                        "a player with no plot rights has no edit, and empty ground is where that" + " costs the most")
                .contains("if(plot==null){returnfalse;}")
                .contains("if(at.isEmpty()){returnfalse;}")
                .contains("returnplot.may(edit.player(),TrustGrade.BUILD);");
    }

    @Test
    @DisplayName("the refusal is our own effect list rather than the editor's message")
    void therefusalIsOurs() throws IOException {
        String saying = bodyOf(codeOf(REFUSALS), "public void sayEditWasHeld(Player player)")
                .replaceAll("\\s+", "");

        assertThat(saying)
                .describedAs("an operator who wants a thud and a red flash writes them, and a message the"
                        + " editor chose is a message they cannot change")
                .contains("effects.run(player,settings.get().onEdit())");
    }

    @Test
    @DisplayName("the switch a world uses to say no is in the shipped world file")
    void theswitchIsShipped() throws IOException {
        String shipped = Files.readString(SHIPPED, StandardCharsets.UTF_8);

        // Shipped on, because a server that installs an editor and a plot plugin wants the two to agree.
        // An operator who wants their own arrangement writes false, which is a decision they can see.
        assertThat(shipped)
                .describedAs("a switch nobody can find is a switch nobody has, and requirement thirty one"
                        + " is about the operator being able to say no")
                .contains("guard-edits = true");
    }
}
