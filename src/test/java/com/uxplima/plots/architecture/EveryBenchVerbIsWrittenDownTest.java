package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every verb on the staff bench reaches a player, carries its own node, and is written down.
 *
 * <p>Requirement eighty one is a list: reset any plot, set any owner, delete, unlock, force a snapshot,
 * end a contest phase, and the inactive list. Two of those were there. The rest existed as things an owner
 * may do to their own plot, and the person who may do them to somebody else's did not.
 *
 * <p><b>The line in the log is the part that is not optional.</b> These are the verbs that take a build
 * down, hand a plot to somebody else and let go of a contest lock. A server where any of that can happen
 * with nobody's name against it is a server where it happens, and the owner who comes back to a plot that
 * is not theirs gets a shrug. It is also the cheapest thing in the whole slice and the first thing anybody
 * would leave out.
 *
 * <p>The other two rules are about where the work runs and what it costs. A player's location belongs to
 * the region that owns them, so every verb takes the coordinate before it touches a store; and the one that
 * writes blocks goes through the path that photographs first, so the rule protecting a build does not
 * depend on who asked.
 */
final class EveryBenchVerbIsWrittenDownTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path BENCH = MAIN.resolve(Path.of("adapter", "inbound", "StaffBench.java"));

    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "command", "AdminCommand.java"));

    private static final Path NODES = Path.of("src", "main", "resources", "paper-plugin.yml");

    /** A method of the seam: a return type, a name, and an argument list ending in a semicolon. */
    private static final Pattern VERB = Pattern.compile("(?m)^\\s{8}void (\\w+)\\(Player staff[^)]*\\);");

    /**
     * What writes something that cannot be taken back.
     *
     * <p>Written out rather than found, and that is the weak part of this test: a verb that writes in a
     * sixth way is a verb this list does not see. It has already happened once. Ending a contest phase
     * writes a file through the sheet rather than a row through a repository, and a break that took its log
     * line out passed until the call was added here.
     *
     * <p>The list is short because the bench is narrow, and anybody adding a verb to it reads this file
     * anyway: the guard above demands a command and a node for the verb, so they are already here.
     */
    private static final List<String> WRITES = List.of(
            "plots.save(", "abandon.run(", "freeze.unlock(", "freeze.relock(", "sheet.write(", "switchOn.test(");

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

    /** Every verb the bench offers, read off the seam rather than listed here. */
    private static List<String> everyVerb() throws IOException {
        List<String> found = new ArrayList<>();
        Matcher verb = VERB.matcher(codeOf(BENCH));
        while (verb.find()) {
            found.add(verb.group(1));
        }
        assertThat(found)
                .describedAs("a reader that finds no verb would let every test below pass by having"
                        + " nothing to demand, which is how a guard dies quietly")
                .contains("reset", "snapshot", "handOver", "delete", "unlock");
        return found;
    }

    @Test
    @DisplayName("every verb is a command somebody can type, behind a node of its own")
    void everyVerbIsACommand() throws IOException {
        String command = codeOf(COMMAND);
        List<String> unreachable = new ArrayList<>();
        List<String> nodes = new ArrayList<>();

        for (String verb : everyVerb()) {
            int at = command.indexOf("bench." + verb + "(");
            if (at < 0) {
                unreachable.add(verb + " (nothing calls it)");
                continue;
            }
            String around = command.substring(Math.max(0, at - 500), at);
            Matcher node = Pattern.compile("@Permission\\(\"(uxmplots\\.admin\\.[a-z-]+)\"\\)")
                    .matcher(around);
            String held = "";
            while (node.find()) {
                held = node.group(1);
            }
            // Either spelling: a branch an operator can rename carries @FromConfig and the library
            // produces the @Subcommand at registration, so the bare form is not in the file.
            boolean isABranch = around.contains("@Subcommand(") || around.contains("@FromConfig(");
            if (!isABranch || held.isEmpty()) {
                unreachable.add(verb + " (no command or no node)");
                continue;
            }
            nodes.add(held);
        }

        assertThat(unreachable).isEmpty();
        // A node each, and not one node that happens to be there. The first version of this asked only
        // that a node was named, and a break that gave the delete the reset's node passed: an operator
        // who wanted somebody to be able to photograph a plot would have handed them the delete with it.
        assertThat(nodes)
                .describedAs("one node covering two verbs is an operator who can hand out the picture or"
                        + " the delete and never one without the other")
                .doesNotHaveDuplicates()
                .hasSize(everyVerb().size());
    }

    @Test
    @DisplayName("every node a bench verb names is one the plugin declares")
    void everyNodeIsDeclared() throws IOException {
        String command = codeOf(COMMAND);
        String declared = Files.readString(NODES, StandardCharsets.UTF_8);
        List<String> undeclared = new ArrayList<>();

        Matcher named = Pattern.compile("@Permission\\(\"(uxmplots\\.admin\\.[a-z-]+)\"\\)")
                .matcher(command);
        while (named.find()) {
            if (!declared.contains("  " + named.group(1) + ":")) {
                undeclared.add(named.group(1));
            }
        }

        assertThat(undeclared)
                .describedAs("a node nothing declares is a node that defaults to whatever the server"
                        + " feels like, which for these verbs is the wrong way to find out")
                .isEmpty();
    }

    @Test
    @DisplayName("nothing on the bench writes without writing down who did it")
    void nothingWritesWithoutSayingSo() throws IOException {
        String bench = codeOf(BENCH);
        List<String> silent = new ArrayList<>();

        Matcher method =
                Pattern.compile("(?m)^\\s{4}private void (\\w+)\\(Player staff").matcher(bench);
        while (method.find()) {
            String body = bodyOf(bench, "private void " + method.group(1) + "(Player staff");
            boolean writes = WRITES.stream().anyMatch(body::contains);
            if (writes && !body.contains("said(")) {
                silent.add(method.group(1));
            }
        }

        assertThat(silent)
                .describedAs("the owner who comes back to a plot that is not theirs gets a shrug. It is"
                        + " also the cheapest thing here and the first thing anybody would leave out")
                .isEmpty();
    }

    @Test
    @DisplayName("a verb about a plot takes the coordinate before it touches a store")
    void thecoordinateIsTakenFirst() throws IOException {
        String bench = codeOf(BENCH);
        String verbs = bodyOf(bench, "Verbs verbs()").replaceAll("\\s+", "");
        List<String> wrong = new ArrayList<>();

        for (String verb : everyVerb()) {
            String body = bodyOf(verbs, "publicvoid" + verb + "(");
            // A verb that never mentions a plot is not about one: ending a contest phase names its own
            // subject, because a contest is not anywhere. Counting every verb was the first version of
            // this and it broke on the day one arrived that has nothing to stand on.
            if (body.contains("plot") && !body.startsWith("{standingOn(staff,plot->")) {
                wrong.add(verb);
            }
        }

        assertThat(wrong)
                .describedAs("a player's location belongs to the region that owns them, and asking for it"
                        + " from the async lane is the one call Folia does not forgive")
                .isEmpty();
        // The order and not the presence. Counting the calls passed a break that moved one inside the
        // async lambda: the call was still there, on the wrong thread, and the general async guard could
        // not see it either because the location is read one method away.
        assertThat(verbs)
                .describedAs("inside the lane, it is the same call on a thread that owns nothing")
                .doesNotContain("async(()->standingOn(");
    }

    @Test
    @DisplayName("a file this plugin caches is read again after it is written")
    void awrittenFileIsReadBack() throws IOException {
        String body = bodyOf(codeOf(BENCH), "void endThePhase(").replaceAll("\\s+", "");

        assertThat(body.indexOf("sheet.write("))
                .describedAs("the contests are held in memory and read on every tick that draws a boss"
                        + " bar. Written and not read back, the file says one phase and the server says"
                        + " another until somebody reloads, which is the worst kind of half done: the"
                        + " operator typed the command, was told it worked, and nothing changed")
                .isNotNegative()
                .isLessThan(body.indexOf("contests.reload()"));
    }

    @Test
    @DisplayName("the verb that writes blocks photographs the plot first, by the owner's own path")
    void thereseTakesAPictureFirst() throws IOException {
        String verbs = bodyOf(codeOf(BENCH), "Verbs verbs()");

        assertThat(verbs)
                .describedAs("the rule that protects a build must not depend on who asked. A staff reset"
                        + " that skipped the picture would be the one reset nobody can undo")
                .contains("snapshots.resetKeepingAPicture(")
                .doesNotContain("operations.reset(");
    }
}
