package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.application.port.ContestVoteRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
import org.junit.jupiter.api.Test;

class JudgeEntryTest {

    private static final List<String> CATEGORIES = List.of("build", "detail", "theme");

    private final UUID judge = UUID.randomUUID();
    private final UUID player = UUID.randomUUID();

    @Test
    void aPlayerScoresOneNumberOnAContestWithCategories() {
        JudgeEntry entry = judgingWith(judge);

        assertThat(entry.scoredBy(player, contest(0.5d, CATEGORIES))).containsExactly(ContestVote.OVERALL);
    }

    @Test
    void aJudgeScoresEveryCategory() {
        JudgeEntry entry = judgingWith(judge);

        assertThat(entry.scoredBy(judge, contest(0.5d, CATEGORIES))).containsExactlyElementsOf(CATEGORIES);
    }

    @Test
    void aJudgeOnAContestWithNoJurySideScoresOneNumber() {
        JudgeEntry entry = judgingWith(judge);

        assertThat(entry.scoredBy(judge, contest(0.0d, CATEGORIES))).containsExactly(ContestVote.OVERALL);
    }

    @Test
    void aJudgeOnAContestWithNoCategoriesScoresOneNumber() {
        JudgeEntry entry = judgingWith(judge);

        assertThat(entry.scoredBy(judge, contest(0.5d, List.of()))).containsExactly(ContestVote.OVERALL);
    }

    private static JudgeEntry judgingWith(UUID judge) {
        return new JudgeEntry(
                unused(ContestEntryRepository.class),
                unused(ContestVoteRepository.class),
                (who, plot) -> Duration.ZERO,
                (who, contest) -> who.equals(judge),
                Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
                unused(PlotRepository.class));
    }

    private static ContestSpec contest(double juryShare, List<String> categories) {
        return new ContestSpec(
                "spring",
                "Spring",
                "A garden",
                "Build a garden.",
                false,
                false,
                EntryMode.OWN_PLOT,
                null,
                null,
                0,
                new ContestSchedule(
                        Instant.EPOCH, Duration.ofHours(1), Duration.ZERO, Duration.ofHours(1), Repeat.ONCE),
                new Judging(1.0d - juryShare, juryShare, Duration.ZERO, "contest.jury", Set.of(), categories));
    }

    /** A store this rule never touches: any call to it fails the test. */
    private static <T> T unused(Class<T> port) {
        return port.cast(
                Proxy.newProxyInstance(port.getClassLoader(), new Class<?>[] {port}, (proxy, method, arguments) -> {
                    throw new AssertionError("scoredBy touched " + port.getSimpleName() + "." + method.getName());
                }));
    }
}
