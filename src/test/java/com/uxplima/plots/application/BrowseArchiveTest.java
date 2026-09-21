package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.archive.HallQuery;
import com.uxplima.plots.domain.archive.HallSort;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Reading the hall of fame.
 *
 * <p>The orders matter more here than anywhere else in the plugin, because this window is the one a server
 * puts on a lobby wall and leaves there. A page two that repeats a row from page one is the failure, and
 * the only defence against it is an order that is total: two builds kept in the same second have to come
 * back in the same sequence every time anybody asks.
 */
final class BrowseArchiveTest {

    private static final Instant SPRING = Instant.parse("2026-03-01T12:00:00Z");
    private static final Instant AUTUMN = Instant.parse("2026-09-01T12:00:00Z");

    private final FakeArchiveRepository archive = new FakeArchiveRepository();
    private final BrowseArchive browse = new BrowseArchive(archive);

    private ArchivedBuild kept(String contest, String name, int place, double score, Instant when) {
        return kept(contest, name, place, score, when, null);
    }

    private ArchivedBuild kept(
            String contest, String name, int place, double score, Instant when, @Nullable String team) {
        ArchivedBuild build = new ArchivedBuild(
                contest,
                name,
                place,
                new PlotId("creative", new PlotCoordinates(place, contest.length())),
                Set.of(UUID.randomUUID()),
                team,
                score,
                when,
                contest + "-" + place);
        archive.keep(build);
        return build;
    }

    private List<String> idsOf(HallQuery query) {
        return browse.run(query).stream()
                .map(build -> build.contest() + ":" + build.place())
                .toList();
    }

    @Nested
    @DisplayName("the orders")
    final class Orders {

        @Test
        @DisplayName("newest first is the most recent contest")
        void newest() {
            kept("spring", "Spring build-off", 1, 4.1, SPRING);
            kept("autumn", "Autumn build-off", 1, 3.9, AUTUMN);

            assertThat(idsOf(HallQuery.EVERYTHING)).containsExactly("autumn:1", "spring:1");
        }

        @Test
        @DisplayName("place puts every first before every second, whatever year it was won")
        void place() {
            kept("spring", "Spring build-off", 1, 4.1, SPRING);
            kept("spring", "Spring build-off", 2, 3.5, SPRING);
            kept("autumn", "Autumn build-off", 1, 3.9, AUTUMN);
            kept("autumn", "Autumn build-off", 2, 3.2, AUTUMN);

            assertThat(idsOf(HallQuery.EVERYTHING.sortedBy(HallSort.PLACE)))
                    .containsExactly("autumn:1", "spring:1", "autumn:2", "spring:2");
        }

        @Test
        @DisplayName("score crosses contests")
        void score() {
            kept("spring", "Spring build-off", 1, 4.9, SPRING);
            kept("autumn", "Autumn build-off", 1, 3.1, AUTUMN);
            kept("autumn", "Autumn build-off", 2, 4.5, AUTUMN);

            assertThat(idsOf(HallQuery.EVERYTHING.sortedBy(HallSort.SCORE)))
                    .containsExactly("spring:1", "autumn:2", "autumn:1");
        }

        @Test
        @DisplayName("are total, so two builds kept in the same second never swap places")
        void aretotal() {
            kept("spring", "Spring build-off", 1, 4.0, SPRING);
            kept("autumn", "Autumn build-off", 1, 4.0, SPRING);
            kept("winter", "Winter build-off", 1, 4.0, SPRING);

            // Everything about these three is identical except the contest, which is what the tie break
            // reads. A page two that repeated a row from page one would come out of exactly this.
            for (HallSort sort : HallSort.values()) {
                assertThat(idsOf(HallQuery.EVERYTHING.sortedBy(sort)))
                        .describedAs("%s", sort)
                        .containsExactly("autumn:1", "spring:1", "winter:1");
            }
        }
    }

    @Nested
    @DisplayName("the filters")
    final class Filters {

        @Test
        @DisplayName("one contest, by its id and not by its name")
        void oneContest() {
            kept("spring", "Spring build-off", 1, 4.1, SPRING);
            kept("autumn", "Autumn build-off", 1, 3.9, AUTUMN);

            assertThat(idsOf(HallQuery.EVERYTHING.inContest("spring"))).containsExactly("spring:1");
        }

        @Test
        @DisplayName("winners only is one row per contest")
        void winnersOnly() {
            kept("spring", "Spring build-off", 1, 4.1, SPRING);
            kept("spring", "Spring build-off", 2, 3.5, SPRING);
            kept("autumn", "Autumn build-off", 1, 3.9, AUTUMN);

            assertThat(idsOf(HallQuery.EVERYTHING.winnersOnly(true))).containsExactly("autumn:1", "spring:1");
        }

        @Test
        @DisplayName("the search reads the contest name and the team, and neither is a player")
        void search() {
            kept("spring", "Spring build-off", 1, 4.1, SPRING, "The Masons");
            kept("autumn", "Autumn build-off", 1, 3.9, AUTUMN);

            // A player's name changes, and a hall of fame that matched the name somebody has today would
            // stop finding last year's winner the day they renamed themselves.
            assertThat(idsOf(HallQuery.EVERYTHING.searchingFor("mason"))).containsExactly("spring:1");
            assertThat(idsOf(HallQuery.EVERYTHING.searchingFor("autumn"))).containsExactly("autumn:1");
        }

        @Test
        @DisplayName("stack, so one contest's winner is one row")
        void stack() {
            kept("spring", "Spring build-off", 1, 4.1, SPRING);
            kept("spring", "Spring build-off", 2, 3.5, SPRING);
            kept("autumn", "Autumn build-off", 1, 3.9, AUTUMN);

            assertThat(idsOf(HallQuery.EVERYTHING.inContest("spring").winnersOnly(true)))
                    .containsExactly("spring:1");
        }

        @Test
        @DisplayName("a contest nobody ran is empty rather than everything")
        void unknownContest() {
            kept("spring", "Spring build-off", 1, 4.1, SPRING);

            assertThat(idsOf(HallQuery.EVERYTHING.inContest("summer"))).isEmpty();
        }
    }

    @Test
    @DisplayName("the contests are listed once each")
    void contestsOnceEach() {
        kept("spring", "Spring build-off", 1, 4.1, SPRING);
        kept("spring", "Spring build-off", 2, 3.5, SPRING);
        kept("autumn", "Autumn build-off", 1, 3.9, AUTUMN);

        assertThat(browse.contests()).containsExactlyInAnyOrder("spring", "autumn");
    }

    @Test
    @DisplayName("an empty archive reads as an empty hall")
    void emptyArchive() {
        assertThat(browse.run(HallQuery.EVERYTHING)).isEmpty();
        assertThat(browse.contests()).isEmpty();
    }
}
