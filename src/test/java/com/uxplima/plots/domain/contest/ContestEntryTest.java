package com.uxplima.plots.domain.contest;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * One build in one contest, and whoever is behind it.
 *
 * <p>Requirement fifty asks for a team, and a set of builders is most of the answer: who is on it, who
 * may join it, and what is left when somebody goes. The rest of that requirement is proved where it
 * happens, in {@code EnterContestTest} and {@code SettleContestTest}.
 *
 * <p>What a set cannot say is which of them put it in, and requirement sixty five needs exactly that: a
 * contest that handed out its own ground says in its file what happens to the plots afterwards, and one
 * of the two answers is called leave with the entrant.
 *
 * <p>So the entrant is kept beside the set. Without it the plot went to whichever id sorted first, which
 * is stable across a restart and means nothing at all to the four people who built the thing, and the
 * comment above that line said "whoever entered it" while the code said something else.
 *
 * <p>Somebody who has left the team is not the entrant any more. Handing a plot to somebody who took
 * themselves out of the contest would be worse than the old rule, not better.
 */
final class ContestEntryTest {

    private static final Instant NOW = Instant.parse("2026-10-05T18:00:00Z");
    private static final PlotId PLOT = PlotId.of("creative", 1, 2);

    private final UUID leader = UUID.randomUUID();
    private final UUID mate = UUID.randomUUID();

    @Test
    @DisplayName("somebody entering alone entered it")
    void aloneIsItsOwnEntrant() {
        assertThat(ContestEntry.alone("build-off", PLOT, leader, NOW).enteredBy())
                .contains(leader);
    }

    @Test
    @DisplayName("a team remembers which of them put it in")
    void ateamRemembersWhoEntered() {
        ContestEntry entry = ContestEntry.team("build-off", PLOT, Set.of(leader), "The Bricklayers", leader, NOW);

        assertThat(entry.with(mate).enteredBy())
                .describedAs("somebody joining afterwards does not become the one who entered it")
                .contains(leader);
        assertThat(entry.with(mate).builders()).containsExactlyInAnyOrder(leader, mate);
    }

    @Test
    @DisplayName("somebody who has left the team did not enter it any more")
    void aleaverIsNoLongerTheEntrant() {
        ContestEntry entry = ContestEntry.team("build-off", PLOT, Set.of(leader), "The Bricklayers", leader, NOW)
                .with(mate);

        // Handing a plot to somebody who took themselves out of the contest would be worse than the rule
        // this replaced, not better.
        assertThat(entry.without(leader).orElseThrow().enteredBy()).isEmpty();
        assertThat(entry.without(mate).orElseThrow().enteredBy()).contains(leader);
    }

    @Test
    @DisplayName("an entry written before the entrant was kept says it does not know")
    void anoldRowSaysItDoesNotKnow() {
        ContestEntry entry = new ContestEntry("build-off", PLOT, Set.of(leader, mate), "The Bricklayers", null, NOW);

        // Which is a contest that was already running when the column was added. The end of it falls back
        // to the old rule rather than to nobody: that is not the moment to refuse to hand a plot over.
        assertThat(entry.enteredBy()).isEmpty();
        assertThat(entry.builders()).containsExactlyInAnyOrder(leader, mate);
    }

    @Test
    @DisplayName("the last person leaving takes the entry with them")
    void thelastLeaverEndsIt() {
        assertThat(ContestEntry.alone("build-off", PLOT, leader, NOW).without(leader))
                .describedAs("an entry with nobody behind it is not an entry, and this type refuses to be" + " one")
                .isEmpty();
    }
}
