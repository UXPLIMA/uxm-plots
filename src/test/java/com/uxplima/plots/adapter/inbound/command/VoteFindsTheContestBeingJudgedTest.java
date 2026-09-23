package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@code /contest vote} with no contest named takes the one being judged.
 *
 * <p>The brief's verb is {@code contest vote}, and it was refused as an incomplete command unless a contest and a
 * number of stars came after it.
 */
final class VoteFindsTheContestBeingJudgedTest {

    private static final Instant NOW = Instant.parse("2026-09-22T12:00:00Z");

    /** Announced {@code ago} before now: building a day, locked twelve hours, judged two days. */
    private static ContestSpec contest(String id, Duration ago) {
        return new ContestSpec(
                id,
                "The " + id,
                "A lighthouse",
                "",
                false,
                false,
                EntryMode.OWN_PLOT,
                null,
                null,
                0,
                new ContestSchedule(
                        NOW.minus(ago), Duration.ofHours(24), Duration.ofHours(12), Duration.ofHours(48), Repeat.ONCE),
                new Judging(1.0d, 0.0d, Duration.ofSeconds(60), "", Set.of(), List.of()));
    }

    @Test
    @DisplayName("only a contest in its judging phase is one a bare vote can mean")
    void onlyTheJudgedCount() {
        ContestSpec building = contest("spring", Duration.ofHours(1));
        ContestSpec judged = contest("summer", Duration.ofHours(40));
        ContestSpec closed = contest("winter", Duration.ofDays(30));

        assertThat(ContestCommand.beingJudged(List.of(building, judged, closed), NOW))
                .containsExactly(judged);
        assertThat(ContestCommand.beingJudged(List.of(building, closed), NOW)).isEmpty();
    }
}
