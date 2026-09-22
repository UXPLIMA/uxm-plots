package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot a contest hands out belongs to nobody until the contest is over.
 *
 * <p>Claiming it is the obvious way to write this, and it costs three things at once.
 *
 * <p>It costs the entrant a plot off their limit for the fortnight, which means the people who build most
 * on a server are the people who cannot enter its contests. It leaves the plugin with a plot to take back,
 * and the code that takes a plot back runs once a month and loses somebody's build the first time it is
 * wrong. And it makes the contest's own {@code afterwards} setting a lie: there is nothing to decide about
 * ground that already changed hands on the day it was handed out.
 *
 * <p>So the entry is the right to build, and it expires the way the contest does: worked out from the
 * clock, never stored, nothing to undo. Ownership is touched exactly once, at the end, by the one class
 * whose whole job is to do what the file said.
 *
 * <p>Requirement sixty five is that file's sentence: a contest that handed out fresh plots says in its own
 * file what happens to them. Both answers are here, and the one that gives a plot away has to give it to
 * the person the setting is named after. <b>It did not.</b> A team is a set of builders and a set has no
 * first, so the plot went to whichever id sorted first, while the comment above that line said "whoever
 * entered it": stable across a restart, and meaningless to the four people who built the thing.
 */
final class NoContestGroundIsClaimedWhileItRunsTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path HANDING = MAIN.resolve(Path.of("application", "HandOutAPlot.java"));

    private static final Path GROUND = MAIN.resolve(Path.of("adapter", "inbound", "ContestGround.java"));

    private static final Path RETURNING = MAIN.resolve(Path.of("adapter", "inbound", "ContestGroundReturn.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("handing a plot out writes no claim")
    void thehandOutClaimsNothing() throws IOException {
        String code = codeOf(HANDING);

        assertThat(code)
                .describedAs("a claim written here costs the entrant a plot off their limit and leaves the"
                        + " plugin with a plot to take back. The entry is the right to build.")
                .doesNotContain("plots.save(")
                .doesNotContain("Plot.claimedBy");
    }

    @Test
    @DisplayName("the plot store is still asked, so a pool over somebody's house skips it")
    void thehandOutAsksWhoOwnsIt() throws IOException {
        assertThat(codeOf(HANDING))
                .describedAs("drawing the pool over ground somebody had already claimed is an operator's"
                        + " mistake, and the one thing it must not cost is the house")
                .contains("plots.find(plot).isEmpty()");
    }

    @Test
    @DisplayName("the right to build comes off the entry and the clock, and is never written down")
    void therightIsWorkedOut() throws IOException {
        String code = codeOf(GROUND);

        assertThat(code)
                .describedAs("a stored right is a right that outlives the contest, and nothing would say so")
                .doesNotContain("save(")
                .doesNotContain("Database");
        assertThat(code)
                .describedAs("the entry says who, and the phase off the clock says when")
                .contains("entries.entryOn(plot)")
                .contains("phaseAt(clock.instant())");
    }

    @Test
    @DisplayName("only the class that reads the file ever changes who owns contest ground")
    void onlytheReturnGivesItAway() throws IOException {
        assertThat(codeOf(RETURNING))
                .describedAs("ownership is touched once, at the end, because the operator wrote"
                        + " leave-with-the-entrant in the contest's own file")
                .contains("Afterwards.LEAVE_WITH_THE_ENTRANT")
                .contains("plots.save(given)");
    }

    @Test
    @DisplayName("the plot goes to whoever entered it, which is what the setting is called")
    void thekeeperIsTheEntrant() throws IOException {
        String returning = codeOf(RETURNING).replaceAll("\\s+", "");

        // The setting is called leave-with-the-entrant. Sorting the set is the fallback for an entry
        // written before the entrant was kept and for one whose entrant has left the team, and it has to
        // stay a fallback: it was the whole rule, under a comment that said this one.
        assertThat(returning.indexOf("UUIDkeeper=entry.enteredBy().orElseGet("))
                .describedAs("a set of builders has no first, so a plot handed to the lowest id is a plot"
                        + " handed to nobody in particular in front of four people who built it")
                .isNotNegative()
                .isLessThan(returning.indexOf("Comparator.comparing(UUID::toString)"));
    }

    @Test
    @DisplayName("both answers the file may give are here, and the pool one keeps nothing")
    void bothAnswersAreHere() throws IOException {
        String returning = codeOf(RETURNING);

        assertThat(returning)
                .describedAs("requirement sixty five is two answers and a contest names one of them")
                .contains("Afterwards.LEAVE_WITH_THE_ENTRANT");
        assertThat(returning)
                .describedAs("and the other puts the ground back rather than leaving a cleared plot owned"
                        + " by the entrant, which would be the same thing with extra steps")
                .contains("operations.reset(");
    }
}
