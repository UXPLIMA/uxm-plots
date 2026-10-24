package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot limit is a node's number plus what was earned plus what was bought, and never one instead of
 * another.
 *
 * <p>Requirement ten says a purchased slot adds to the limit. The word is doing work. The three numbers
 * are decided by different people at different times: a rank's number is a decision about what a rank is
 * worth, a level's is about what building well earns, and a slot's price is about what a plot is worth. A
 * limit that took the largest of them, or the last one written, would make two of those three decisions
 * pointless, and which two would depend on who the player happened to be.
 *
 * <p>The failure is quiet. Nobody notices a rank stopping working, because the people it stopped working
 * for are the people who bought something and are pleased with their number.
 *
 * <p>Two other things are held here because they are one line away.
 *
 * <p><b>Nothing is added to an uncapped limit.</b> Zero means no limit in this plugin, and adding two to
 * it makes it a limit of two: the one player on the server who was allowed everything is suddenly allowed
 * two plots. It is the worst possible direction for a defect like this to go.
 *
 * <p><b>Nothing takes a bought slot back.</b> Same rule as the shop, same reason: refunding somebody by
 * deleting what they bought is taking the money and then the thing.
 */
final class WhatIsBoughtAddsToTheNodeTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path LIMITS = MAIN.resolve(Path.of("adapter", "outbound", "PermissionPlotLimits.java"));

    private static final Path PORT = MAIN.resolve(Path.of("application", "port", "SlotRepository.java"));

    private static final Path STORE = MAIN.resolve(Path.of("adapter", "outbound", "store", "SqlSlotRepository.java"));

    private static final Path MIGRATION = Path.of("src", "main", "resources", "db", "migration", "V19__slots.sql");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** The body of a method, so a line elsewhere in the file cannot answer for this one. */
    private static String methodOf(Path file, String signature) throws IOException {
        String code = codeOf(file);
        int start = code.indexOf(signature);
        assertThat(start)
                .describedAs("%s has been renamed, and this guard now proves nothing", signature)
                .isNotNegative();
        return code.substring(start, code.indexOf("\n    }", start));
    }

    @Test
    @DisplayName("the total is the node plus what was earned plus what was bought")
    void allthreeAreAdded() throws IOException {
        String packed = methodOf(LIMITS, "public int everywhere(UUID player)").replaceAll("\\s+", "");

        assertThat(packed)
                .describedAs("a limit that took the largest of the three, or the last one written, would"
                        + " make two of three decisions pointless, and quietly: the people a rank stopped"
                        + " working for are the people who bought something and are pleased with their"
                        + " number")
                .contains("fromNode+earned.applyAsInt(player)+bought.applyAsInt(player)");
    }

    @Test
    @DisplayName("nothing is added to a limit that was no limit")
    void nothingIsAddedToUnlimited() throws IOException {
        String packed = methodOf(LIMITS, "public int everywhere(UUID player)").replaceAll("\\s+", "");

        assertThat(packed)
                .describedAs("zero means no limit here, and adding two to it makes it a limit of two: the"
                        + " one player who was allowed everything is suddenly allowed two plots")
                .contains("fromNode<=NO_LIMIT?fromNode:");
    }

    @Test
    @DisplayName("nothing takes a bought slot back")
    void nothingIsTakenBack() throws IOException {
        assertThat(codeOf(PORT))
                .describedAs(
                        "refunding somebody by deleting what they bought is taking the money and" + " then the thing")
                .doesNotContain("void remove")
                .doesNotContain("void forget")
                .doesNotContain("int subtract");
        assertThat(codeOf(STORE))
                .describedAs("the one delete is the row being rewritten on the line above the insert that"
                        + " replaces it, which is how the count is kept in step with memory")
                .contains("deleteOneSql, statement -> statement.setString(1, player.toString())");
        assertThat(Files.readString(MIGRATION, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*--[^\\n]*$", ""))
                .describedAs("and the column is a count rather than a row per slot, so ten purchases are"
                        + " one number and not ten rows saying the same word")
                .contains("slots     INT");
    }

    @Test
    @DisplayName("the count never goes down")
    void itonlyClimbs() throws IOException {
        String method = methodOf(STORE, "public int add(UUID player, int slots)");

        assertThat(method)
                .describedAs("a call asking to add nought or less is a caller that has worked something"
                        + " out wrongly, and the row must not move for it")
                .contains("if (slots < 1)");
        assertThat(method)
                .describedAs("what is written is what was there plus what was bought")
                .contains("int held = of(player) + slots;");
    }
}
