package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * An entry stays still until the picture of it has been taken.
 *
 * <p>Requirement fifty three freezes an entry from the end of building until judging closes, and requirement
 * sixty three takes the winner's picture at the moment judging closes. The freeze ended at that moment by the
 * clock, and the settlement that takes the picture comes round once a minute, then forgets the run's entries
 * before the picture is finished. The owner had that minute and those ticks to change the build that won.
 */
final class ContestFreezeTest {

    /** Announced on the first of the month at six in the evening, in the zone the files are read in. */
    private static final Instant ANNOUNCED = Instant.parse("2026-10-01T18:00:00Z");

    /** Seventy two hours of building, twelve locked and forty eight of judging: closed on the seventh. */
    private static final Instant JUDGING = ANNOUNCED.plusSeconds(3_600L * 100);

    private static final Instant CLOSED = ANNOUNCED.plusSeconds(3_600L * 140);

    private static final String FILE = """
            name = "The Build Off"
            theme = "A lighthouse"
            entry-mode = "own-plot"
            schedule {
              announced-at = "2026-10-01 18:00"
              building-hours = 72
              locked-hours = 12
              judging-hours = 48
              repeat = "once"
            }
            """;

    @TempDir
    Path folder;

    private final PlotId plot = PlotId.of("creative", 1, 2);
    private final List<ContestEntry> entries = new ArrayList<>();
    private final Map<PlotId, String> photographing = new HashMap<>();
    private boolean settled;
    private ContestFiles contests;

    @BeforeEach
    void setUp() throws IOException {
        Files.writeString(folder.resolve("build-off.conf"), FILE, StandardCharsets.UTF_8);
        contests = new ContestFiles(folder, ZoneOffset.UTC, problem -> {});
        contests.reload();
        entries.add(ContestEntry.alone("build-off", plot, UUID.randomUUID(), ANNOUNCED));
    }

    private ContestFreeze at(Instant now) {
        return new ContestFreeze(
                store(),
                contests,
                Clock.fixed(now, ZoneOffset.UTC),
                (contest, since) -> settled,
                where -> Optional.ofNullable(photographing.get(where)));
    }

    @Test
    @DisplayName("an entry is frozen while it is judged")
    void frozenWhileJudged() {
        assertThat(contests.find("build-off")).isPresent();
        assertThat(at(JUDGING).isFrozen(plot)).isTrue();
    }

    @Test
    @DisplayName("stays frozen once judging closes, until the run is settled")
    void frozenUntilSettled() {
        assertThat(at(CLOSED).isFrozen(plot))
                .describedAs("judging has closed and the picture of what won has not been taken")
                .isTrue();

        settled = true;
        assertThat(at(CLOSED).isFrozen(plot)).isFalse();
    }

    @Test
    @DisplayName("stays frozen while its picture is taken, after the entries are forgotten")
    void frozenWhilePhotographed() {
        settled = true;
        entries.clear();
        photographing.put(plot, "build-off");

        assertThat(at(CLOSED).isFrozen(plot))
                .describedAs("the settlement forgot the entry before the picture finished")
                .isTrue();

        photographing.clear();
        assertThat(at(CLOSED).isFrozen(plot)).isFalse();
    }

    @Test
    @DisplayName("every square of an entered merge is frozen, not only the root the entry is written on")
    void everySquareOfAMergeIsFrozen() {
        PlotId member = PlotId.of("creative", 2, 2);
        ContestFreeze freeze = new ContestFreeze(
                store(),
                contests,
                Clock.fixed(JUDGING, ZoneOffset.UTC),
                (contest, since) -> settled,
                where -> Optional.empty(),
                square -> square.equals(member) ? plot : square);

        assertThat(freeze.isFrozen(member))
                .describedAs("the owner could otherwise keep building on the rest of the entry while it is judged")
                .isTrue();
        assertThat(freeze.unlock(member)).isTrue();
        assertThat(freeze.isFrozen(plot))
                .describedAs("letting go of a square lets go of the build")
                .isFalse();
    }

    @Test
    @DisplayName("a member of staff can still let it go by hand")
    void staffCanLetGo() {
        ContestFreeze freeze = at(CLOSED);

        assertThat(freeze.unlock(plot)).isTrue();
        assertThat(freeze.isFrozen(plot)).isFalse();
    }

    private ContestEntryRepository store() {
        return new ContestEntryRepository() {
            @Override
            public List<ContestEntry> of(String contest) {
                return entries.stream()
                        .filter(entry -> entry.contest().equals(contest))
                        .toList();
            }

            @Override
            public Optional<ContestEntry> entryOf(String contest, UUID player) {
                return of(contest).stream()
                        .filter(entry -> entry.isBuiltBy(player))
                        .findFirst();
            }

            @Override
            public Optional<ContestEntry> entryOn(PlotId where) {
                return entries.stream()
                        .filter(entry -> entry.plot().equals(where))
                        .findFirst();
            }

            @Override
            public void save(ContestEntry entry) {
                entries.add(entry);
            }

            @Override
            public void remove(String contest, PlotId where) {
                entries.removeIf(
                        entry -> entry.contest().equals(contest) && entry.plot().equals(where));
            }

            @Override
            public void forget(String contest) {
                entries.removeIf(entry -> entry.contest().equals(contest));
            }
        };
    }
}
