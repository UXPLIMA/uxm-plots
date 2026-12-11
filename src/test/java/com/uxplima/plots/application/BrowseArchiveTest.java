package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.uxplima.plots.application.port.ArchiveRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.archive.HallQuery;
import com.uxplima.plots.domain.archive.HallSort;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.junit.jupiter.api.Test;

class BrowseArchiveTest {

    private static final Instant SPRING = Instant.parse("2026-04-01T12:00:00Z");
    private static final Instant SUMMER = Instant.parse("2026-07-01T12:00:00Z");
    private static final java.util.UUID BUILDER = java.util.UUID.nameUUIDFromBytes(new byte[] {1});

    private final List<ArchivedBuild> kept = new ArrayList<>();
    private final BrowseArchive browse = new BrowseArchive(new ArchiveRepository() {
        @Override
        public List<ArchivedBuild> all() {
            return List.copyOf(kept);
        }

        @Override
        public Optional<ArchivedBuild> at(String contest, int place) {
            return kept.stream()
                    .filter(build -> build.contest().equals(contest) && build.place() == place)
                    .findFirst();
        }

        @Override
        public void keep(ArchivedBuild build) {
            kept.add(build);
        }
    });

    @Test
    void theBuildsOfOneContestRunInPlaceOrderHoweverTheyWereKept() {
        // Kept a few milliseconds apart, in the order the archiver happened to reach them.
        keep("summer", 4, SUMMER);
        keep("summer", 2, SUMMER.plusMillis(3));
        keep("summer", 1, SUMMER.plusMillis(7));
        keep("summer", 3, SUMMER.plusMillis(9));
        keep("spring", 2, SPRING);
        keep("spring", 1, SPRING.plusMillis(5));

        List<String> newest = read(HallSort.NEWEST);
        List<String> oldest = read(HallSort.OLDEST);

        assertThat(newest).containsExactly("summer 1", "summer 2", "summer 3", "summer 4", "spring 1", "spring 2");
        assertThat(oldest).containsExactly("spring 1", "spring 2", "summer 1", "summer 2", "summer 3", "summer 4");
    }

    private List<String> read(HallSort sort) {
        HallQuery query = new HallQuery("", "", false, sort);
        return browse.run(query).stream()
                .map(build -> build.contest() + " " + build.place())
                .toList();
    }

    private void keep(String contest, int place, Instant at) {
        kept.add(new ArchivedBuild(
                contest,
                contest,
                place,
                PlotId.of("plots", place, 0),
                Set.of(BUILDER),
                null,
                1.0d,
                at,
                contest + place));
    }
}
