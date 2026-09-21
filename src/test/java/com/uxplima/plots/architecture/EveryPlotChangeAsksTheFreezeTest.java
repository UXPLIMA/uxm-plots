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

    /** The two gates, and what each of them must ask. */
    private static final List<String> GATES = List.of("PlotAccess.java", "OwnerGate.java");

    @Test
    @DisplayName("both gates onto a plot's blocks ask the contest freeze")
    void bothgatesAskTheFreeze() throws IOException {
        List<String> silent = new ArrayList<>();

        for (String gate : GATES) {
            String source = Files.readString(INBOUND.resolve(gate), StandardCharsets.UTF_8);
            if (!source.contains("freeze.isFrozen(") && !source.contains("freeze.frozenBy(")) {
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
