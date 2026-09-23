package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Everything that can change a plot's blocks asks whether the plot is being judged.
 *
 * <p>Requirement 53 in one line: an entry is frozen from the moment building ends until judging closes. It
 * is the rule every competitor leaves open, and leaving it open is not a small thing. Without it an
 * entrant walks back onto their build while people are voting on it and repairs the corner somebody
 * mentioned, and the contest is decided by who was online during judging.
 *
 * <p>There are two ways onto a plot's blocks and both of them have to ask. A block event goes through
 * {@code PlotAccess}, and everything else, a reset, a snapshot put back, a template applied, goes through
 * {@code OwnerGate}. An entrant who cannot place a block but can restore a snapshot has not been stopped:
 * they have been told which command to use.
 *
 * <p>This is checked at the two gates rather than at every caller, which is the point of having two gates.
 * A third way onto the blocks would have to be a third gate, and that is a change big enough that whoever
 * makes it will read this.
 */
final class EveryPlotChangeAsksTheFreezeTest {

    private static final Path INBOUND = Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound");

    /**
     * The gates, and what each of them must ask.
     *
     * <p>Two, then three. A world editor's edit goes through no listener, so the boundary that holds it is a
     * gate of its own, and it asked who may build and not whether the plot was being judged: the owner could
     * fill or paste over their entry while people voted on it.
     */
    private static final List<String> GATES = List.of("PlotAccess.java", "OwnerGate.java", "EditBoundaries.java");

    @Test
    @DisplayName("both gates onto a plot's blocks ask the contest freeze")
    void bothgatesAskTheFreeze() throws IOException {
        List<String> silent = new ArrayList<>();

        for (String gate : GATES) {
            String source = Files.readString(INBOUND.resolve(gate), StandardCharsets.UTF_8);
            if (!source.contains("freeze.isFrozen(")
                    && !source.contains("freeze.frozenBy(")
                    && !source.contains("judged.test(")) {
                silent.add(gate);
            }
        }

        assertThat(silent)
                .describedAs("A gate onto a plot's blocks that never asks the freeze is a way for a contest"
                        + " entrant to repair their build while people vote on it, which is how contests are"
                        + " won in this market. Ask ContestFreeze before deciding.")
                .isEmpty();
    }

    @Test
    @DisplayName("the freeze refuses the owner too, or it would stop nobody who matters")
    void thefreezeRefusesTheOwner() throws IOException {
        String access = Files.readString(INBOUND.resolve("PlotAccess.java"), StandardCharsets.UTF_8);
        String gate = Files.readString(INBOUND.resolve("OwnerGate.java"), StandardCharsets.UTF_8);

        // In PlotAccess the freeze is asked before the plot is read at all, and in OwnerGate before the
        // ownership question. A freeze asked after either would be a freeze that lets the one person it
        // exists to stop walk straight through it.
        assertThat(access.indexOf("freeze.isFrozen("))
                .describedAs("the freeze has to be asked before the trust check, or the owner is past it")
                .isLessThan(access.indexOf("plot.may("));
        assertThat(gate.indexOf("freeze.isFrozen("))
                .describedAs("the freeze has to be asked before the ownership check, or the owner is past it")
                .isLessThan(gate.indexOf("owner.run("));
    }

    /** What writes a plot's blocks, as the work queue's own verbs. Taking a picture reads and is not here. */
    private static final List<String> WRITES = List.of(
            "operations.restore(",
            "operations.show(",
            "operations.openTheSeam(",
            "operations.closeTheSeam(",
            "operations.openTheCrossing(",
            "operations.openTheWalls(",
            "operations.closeTheCrossing(",
            "operations.reset(",
            "operations.clear(",
            "operations.setSurface(",
            "operations.setBiome(",
            "operations.markClaimed(");

    /** What a writer that asks for itself says. */
    private static final List<String> ASKS = List.of("freeze.isFrozen(", "freeze.frozenBy(", "judged.test(");

    /**
     * The writers that do not ask, each with why it does not need to.
     *
     * <p>A reason, not a pass. A file named here writes blocks without asking the freeze, so the sentence
     * beside it is the whole of the argument that no entry is touched, and it is read by whoever adds the
     * next writer: a writer this list does not name fails the case below until somebody writes its reason.
     */
    private static final java.util.Map<String, String> REACHED_ANOTHER_WAY = java.util.Map.of(
            "PlotSnapshots.java",
                    "its restore, reset and clear run only as verbs handed to OwnerGate, and the walls it"
                            + " takes out after a merged reset are inside squares that verb just reset",
            "PlotTemplates.java",
                    "apply runs through OwnerGate, and a starter layout goes on a plot claimed a"
                            + " moment ago, which has no entry on it",
            "PlotSurfaces.java", "every face is laid through OwnerGate by the command and the panel",
            "PlotBiomes.java", "a biome is set through OwnerGate by the command",
            "ClaimedWalls.java",
                    "repaints the wall that says whose a plot is, on a claim or a release, and never"
                            + " the build inside it",
            "ContestGroundReturn.java", "runs when a contest is settled, after judging has closed",
            "ViewingPlots.java", "writes only set aside ground that nobody claims and no contest has entered");

    /**
     * Every way onto a plot's blocks either asks the freeze or is named with its reason.
     *
     * <p>The two gates above were the whole of this guard, and its own words said a third way onto the blocks
     * would have to be a third gate, big enough that whoever made it would read this. Merging was a third way
     * and nobody did: joining the plot next door opens the seam into the entry and parting them writes it
     * back, and neither asked. So the ways are found now rather than trusted.
     */
    @Test
    @DisplayName("every writer of a plot's blocks asks the freeze or says why it need not")
    void everyWriterIsAccountedFor() throws IOException {
        java.util.Set<String> writers = new java.util.TreeSet<>();
        java.util.Set<String> asking = new java.util.TreeSet<>();
        try (java.util.stream.Stream<Path> files = Files.walk(Path.of("src", "main", "java"))) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                // Packed, because the formatter breaks a chain before the dot and a call is still a call.
                String source = Files.readString(file, StandardCharsets.UTF_8).replaceAll("\\s+", "");
                if (WRITES.stream().noneMatch(source::contains)) {
                    continue;
                }
                String name = file.getFileName().toString();
                writers.add(name);
                if (ASKS.stream().anyMatch(source::contains)) {
                    asking.add(name);
                }
            }
        }
        java.util.Set<String> unaccounted = new java.util.TreeSet<>(writers);
        unaccounted.removeAll(asking);
        unaccounted.removeAll(REACHED_ANOTHER_WAY.keySet());
        java.util.Set<String> stale = new java.util.TreeSet<>(REACHED_ANOTHER_WAY.keySet());
        stale.removeAll(writers);

        assertThat(writers)
                .describedAs("no writer was found, which is a scan that stopped matching")
                .isNotEmpty();
        assertThat(unaccounted)
                .describedAs("this writes a plot's blocks and neither asks the contest freeze nor says why it"
                        + " need not. An entry being judged can be changed through it")
                .isEmpty();
        assertThat(stale)
                .describedAs("named as a writer with a reason, and it writes nothing any more")
                .isEmpty();

        // The one reason a line can prove: viewing ground is asked about entries, which on handed out ground
        // are claimed by nobody.
        String viewing = Files.readString(INBOUND.resolve("ViewingPlots.java"), StandardCharsets.UTF_8);
        assertThat(viewing)
                .describedAs("a viewing copy pasted over a contest entry is the same edit a freeze refuses")
                .contains("!entered.test(plot)");
    }

    @Test
    @DisplayName("the gates were really read, so a clean pass is not two missing files")
    void thegatesWereRead() throws IOException {
        for (String gate : GATES) {
            assertThat(Files.readString(INBOUND.resolve(gate), StandardCharsets.UTF_8))
                    .describedAs("%s", gate)
                    .isNotBlank();
        }
    }
}
