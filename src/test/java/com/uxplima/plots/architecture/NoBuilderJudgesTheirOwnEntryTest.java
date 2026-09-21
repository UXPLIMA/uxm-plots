package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Nobody judges a build they are behind, and the check comes first.
 *
 * <p>This is the defence every competitor in this market leaves open, and leaving it open is not a small
 * thing: a contest without it is won by whoever entered with three accounts, and no dwell time, cooldown or
 * jury weighting makes up for it. A server that runs one contest like that runs no more.
 *
 * <p>Two places have to hold it and they are different shapes. Casting a vote has to refuse it, and the
 * tour has to never offer it in the first place: a tour that offered somebody their own build would send
 * them to it, show them the scorecard, and refuse them at the last step, which reads as a bug rather than
 * as a rule.
 *
 * <p>The ordering half is the part worth guarding. The check is cheap, every other defence is not, and a
 * reviewer tidying the method will want to put the expensive dwell lookup first. That reordering is
 * harmless until the day the dwell lookup is refactored to write something, and by then nobody remembers
 * why the cheap check was at the top.
 */
final class NoBuilderJudgesTheirOwnEntryTest {

    private static final Path JUDGING =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "application", "JudgeEntry.java");

    @Test
    @DisplayName("casting a vote refuses the builder, and the tour never offers them their own")
    void bothplacesRefuseTheBuilder() throws IOException {
        String source = Files.readString(JUDGING, StandardCharsets.UTF_8);

        assertThat(countOf(source, "isBuiltBy("))
                .describedAs("Two places have to ask: the vote refuses the builder, and the tour never"
                        + " offers them their own entry. A tour that offered it would send them to the build,"
                        + " show them the scorecard and refuse them at the last step, which reads as a bug.")
                .isGreaterThanOrEqualTo(2);
    }

    @Test
    @DisplayName("the builder check comes before every other defence, because the others cost more")
    void thebuilderCheckComesFirst() throws IOException {
        String source = Files.readString(JUDGING, StandardCharsets.UTF_8);

        int builder = source.indexOf("entry.isBuiltBy(voter)");
        int dwell = source.indexOf("dwell.of(");
        int save = source.indexOf("votes.save(");

        assertThat(builder)
                .describedAs("the vote path has to ask whether they built it")
                .isPositive();
        assertThat(builder)
                .describedAs("a builder must be turned away before anything expensive is asked about them")
                .isLessThan(dwell);
        assertThat(builder)
                .describedAs("a builder must be turned away before a vote is written, which is the whole rule")
                .isLessThan(save);
    }

    @Test
    @DisplayName("the file was really read, so a clean pass is not a missing file")
    void thefileWasRead() throws IOException {
        assertThat(Files.readString(JUDGING, StandardCharsets.UTF_8))
                .describedAs("this is the class that judges an entry, so a file without a judge method is"
                        + " not the file this guard was written for")
                .contains("public Outcome judge(");
    }

    private static int countOf(String source, String what) {
        int count = 0;
        int at = source.indexOf(what);
        while (at >= 0) {
            count++;
            at = source.indexOf(what, at + what.length());
        }
        return count;
    }
}
