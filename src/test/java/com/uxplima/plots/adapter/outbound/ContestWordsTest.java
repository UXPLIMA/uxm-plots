package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The contest placeholders: the running contest by default, any contest by id, and blank between contests.
 *
 * <p>The brief lists the running contest, its phase, the time left in it, whether the player has entered and
 * how many entries it holds among the placeholders a server gets. The boss bar was the only place any of it
 * was said.
 */
final class ContestWordsTest {

    private static final Instant NOW = Instant.parse("2026-09-22T12:00:00Z");

    private final UUID player = UUID.randomUUID();
    private final List<ContestSpec> contests = new ArrayList<>();
    private final List<ContestEntry> held = new ArrayList<>();

    private final ContestEntryRepository entries = new ContestEntryRepository() {
        @Override
        public List<ContestEntry> of(String contest) {
            return held.stream()
                    .filter(entry -> entry.contest().equals(contest))
                    .toList();
        }

        @Override
        public Optional<ContestEntry> entryOf(String contest, UUID who) {
            return of(contest).stream()
                    .filter(entry -> entry.builders().contains(who))
                    .findFirst();
        }

        @Override
        public Optional<ContestEntry> entryOn(PlotId plot) {
            return held.stream().filter(entry -> entry.plot().equals(plot)).findFirst();
        }

        @Override
        public void save(ContestEntry entry) {
            held.add(entry);
        }

        @Override
        public void remove(String contest, PlotId plot) {
            held.removeIf(
                    entry -> entry.contest().equals(contest) && entry.plot().equals(plot));
        }

        @Override
        public void forget(String contest) {
            held.removeIf(entry -> entry.contest().equals(contest));
        }
    };

    private final ContestWords words = new ContestWords(() -> contests, entries, Clock.fixed(NOW, ZoneOffset.UTC));

    /** A contest announced {@code ago} before now, building for a day, locked for twelve hours, judged for two days. */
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
    @DisplayName("the running contest answers its name, phase, minutes left and entries")
    void theRunningOneAnswers() {
        contests.add(contest("autumn", Duration.ofHours(1)));
        held.add(ContestEntry.alone("autumn", PlotId.of("creative", 1, 1), player, NOW));

        assertThat(words.answer(player, "name")).isEqualTo("The autumn");
        assertThat(words.answer(player, "id")).isEqualTo("autumn");
        assertThat(words.answer(player, "phase")).isEqualTo("building");
        assertThat(words.answer(player, "left")).isEqualTo("1380");
        assertThat(words.answer(player, "entered")).isEqualTo("true");
        assertThat(words.answer(UUID.randomUUID(), "entered")).isEqualTo("false");
        assertThat(words.answer(player, "entries")).isEqualTo("1");
    }

    @Test
    @DisplayName("of several running, the first by id, so the answer holds still while nothing changes")
    void theFirstByIdRuns() {
        contests.add(contest("winter", Duration.ofHours(2)));
        contests.add(contest("autumn", Duration.ofHours(30)));

        assertThat(words.answer(player, "id")).isEqualTo("autumn");
        assertThat(words.answer(player, "phase")).isEqualTo("locked");
    }

    @Test
    @DisplayName("a contest not yet building or already closed is not the running one, and the line reads blank")
    void nothingRunningIsBlank() {
        contests.add(contest("later", Duration.ofHours(-5)));
        contests.add(contest("over", Duration.ofDays(30)));

        assertThat(words.answer(player, "name"))
                .describedAs("blank rather than the placeholder's own spelling, between contests")
                .isEmpty();
    }

    @Test
    @DisplayName("a contest named by id answers whatever phase it is in")
    void anyContestById() {
        contests.add(contest("later", Duration.ofHours(-5)));

        assertThat(words.answer(player, "later_phase")).isEqualTo("announced");
        assertThat(words.answer(player, "nobody_phase")).isEmpty();
    }

    @Test
    @DisplayName("a field it does not know is not answered, so the operator sees their own typo")
    void anUnknownFieldIsNull() {
        contests.add(contest("autumn", Duration.ofHours(1)));

        assertThat(words.answer(player, "phaze")).isNull();
        assertThat(words.answer(player, "autumn_phaze")).isNull();
    }
}
