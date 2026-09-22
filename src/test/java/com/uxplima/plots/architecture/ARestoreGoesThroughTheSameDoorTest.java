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
 * Putting a picture back is a block operation like every other one, and it goes through the same door.
 *
 * <p>Requirement twenty eight is two clauses and the second is the one that matters: restore is a queued
 * batch job like every other block operation, <b>and it refuses while the plot is locked for a contest.</b>
 *
 * <p>The lock is requirement fifty three from the other end. An entrant who cannot place a block but can
 * put a snapshot back has not been stopped from repairing their build while people vote on it: they have
 * been told which command to use. Every other way of writing over a plot goes through the owner gate and
 * is refused there; a restore that reached the snapshot runner directly would be the one that did not,
 * and nothing about it would look like a way round anything.
 *
 * <p>So there is one caller, and it is the gate. Not "the caller asks the freeze as well", because that is
 * the second copy of a rule, and the copy nobody is looking at is the one that keeps the old answer.
 *
 * <p>The first clause is held next door by {@code EveryOperationIsReachableTest}, which walks every public
 * operation and demands each hands its work to the queue. What is held here is that the restore anybody
 * can reach is that operation and not a shortcut past it.
 *
 * <p>Requirement twenty eight in one sentence, then: one door, the freeze in front of it, and the same
 * machinery behind it as every other way of writing over a plot.
 */
final class ARestoreGoesThroughTheSameDoorTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotCommand.java"));

    private static final Path RUNNER = MAIN.resolve(Path.of("adapter", "outbound", "snapshot", "PlotSnapshots.java"));

    private static final Path GATE = MAIN.resolve(Path.of("adapter", "inbound", "OwnerGate.java"));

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
    @DisplayName("the snapshot runner is reached from one place, and that place is the gate")
    void onecallerAndItIsTheGate() throws IOException {
        List<String> callers = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(RUNNER)) {
                    continue;
                }
                String code = codeOf(file).replaceAll("\\s+", "");
                if (code.contains("snapshots().restore(") || code.contains("snapshots.restore(")) {
                    callers.add(file.getFileName().toString());
                }
            }
        }

        assertThat(callers)
                .describedAs("a second way in is a second place the freeze has to be remembered, and the"
                        + " one nobody is looking at is the one that keeps the old answer")
                .containsExactly("PlotCommand.java");

        String restoring = bodyOf(codeOf(COMMAND), "public void snapshotRestore(Sender sender");
        assertThat(restoring.indexOf("onTheirOwnPlot("))
                .describedAs("every other way of writing over a plot goes through the owner gate, and a"
                        + " restore that did not would be the one way round the lock")
                .isNotNegative()
                .isLessThan(restoring.indexOf("snapshots().restore("));
    }

    @Test
    @DisplayName("the gate refuses a plot that is being judged, before it asks anything about owners")
    void thegateRefusesAFrozenPlot() throws IOException {
        String opening = bodyOf(codeOf(GATE), "public void run(Player player, PlotId plot, Allowed verb)");

        // Before the ownership question, because this refuses the owner too. A snapshot put back during
        // judging is a build repaired while people vote on it, which is the whole of what freezing an
        // entry prevents, and the owner is exactly who would do it.
        assertThat(opening.indexOf("freeze.isFrozen(plot)"))
                .describedAs("an entrant who cannot place a block but can put a snapshot back has not"
                        + " been stopped, they have been told which command to use")
                .isNotNegative()
                .isLessThan(opening.indexOf("owner.run("));
    }

    @Test
    @DisplayName("a restore is handed to the block operations, not written where the command stands")
    void arestoreIsQueuedWork() throws IOException {
        String restoring = bodyOf(codeOf(RUNNER), "public void restore(Player player, PlotId plot");

        // Requirement twenty eight's first clause, at the seam where it could be lost. That every
        // operation hands its work to the queue is held next door; this is that the runner uses one
        // rather than walking the blocks itself, which would be half a million of them on whichever
        // thread the command arrived on.
        assertThat(restoring)
                .describedAs("like every other block operation means through the same machinery, or the"
                        + " promise covers everything except the one that puts a whole plot back")
                .contains("operations.restore(");
        assertThat(restoring)
                .describedAs("and the file is read on the async lane first, because a disk read on a"
                        + " region is the region waiting for a disk")
                .contains("scheduler.async(");
    }
}
