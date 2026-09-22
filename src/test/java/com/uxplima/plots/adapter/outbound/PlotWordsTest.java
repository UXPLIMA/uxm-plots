package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.RatingRepository;
import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.Rating;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.TrustGrade;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * What this plugin says about a plot, in the one vocabulary a window and a scoreboard share.
 *
 * <p>The case that matters most is the unrated plot. Nought out of five reads as bad and an unrated plot is
 * unseen, which is the opposite thing, so it has to come back empty and let whatever draws it decide. The
 * others are about a free plot still answering where it is, because the panel is drawn on free plots.
 *
 * <p>Requirement seventy two's middle clause is here: what a plot has been tipped is shown on the plot.
 * In every money anybody tipped it in and never a sum of them, because there is no exchange rate in this
 * plugin and a line that added two together would be inventing one on a sign. The tipping itself is in
 * {@code TipBuilderTest} and the board is held by {@code EveryBoardReachesEveryPlaceTest}.
 */
final class PlotWordsTest {

    private static final Instant CLAIMED = Instant.parse("2026-09-01T12:00:00Z");
    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 3, 4);

    private final InMemoryPlots plots = new InMemoryPlots();
    private final InMemoryRatings ratings = new InMemoryRatings();
    private final InMemoryVisits visits = new InMemoryVisits();
    private final InMemoryTips tips = new InMemoryTips();

    /** The notes owners have pinned, by plot, which is what the guestbook's memory answers. */
    private final java.util.Map<PlotId, PlotWords.Pinned> pinned = new java.util.HashMap<>();

    private final PlotWords words = new PlotWords(
            new PlotCardSource(
                    plots,
                    new PlotScores(
                            ratings,
                            () -> new PluginSettings.RatingRules(
                                    java.time.Duration.ofSeconds(30),
                                    java.time.Duration.ofHours(1),
                                    java.time.Duration.ofDays(7),
                                    0.5d,
                                    5,
                                    3.0d,
                                    java.util.List.of()),
                            Clock.fixed(NOW, ZoneOffset.UTC),
                            visits),
                    visits,
                    tips,
                    who -> who.equals(owner) ? "Ayse" : "Somebody"),
            plots,
            new com.uxplima.plots.application.PlotLevels(
                    ratings,
                    visits,
                    tips,
                    new NoResults(),
                    () -> com.uxplima.plots.domain.level.LevelCurve.DEFAULT,
                    () -> com.uxplima.plots.domain.level.LevelWeights.DEFAULT),
            new com.uxplima.plots.application.PlotHonours(
                    java.util.List::of, java.util.List::of, plot -> java.util.Optional.empty()),
            plot -> java.util.Optional.ofNullable(pinned.get(plot)),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Nested
    @DisplayName("a claimed plot")
    final class Claimed {

        @Test
        @DisplayName("answers every name the vocabulary offers")
        void answersEveryName() {
            plots.given(Plot.claimedBy(id, owner, CLAIMED)
                    .renamedTo(PlotName.of("Cathedral", 32))
                    .withMember(friend, java.util.Set.of(TrustGrade.BUILD))
                    .withBan(stranger));
            ratings.given(Rating.plain(id, friend, new Stars(4), NOW));
            visits.given(id, 7);

            assertThat(words.of(id, "plot_id")).isEqualTo("creative:3;4");
            assertThat(words.of(id, "plot_world")).isEqualTo("creative");
            assertThat(words.of(id, "plot_owner")).isEqualTo("Ayse");
            assertThat(words.of(id, "plot_name")).isEqualTo("Cathedral");
            assertThat(words.of(id, "plot_members")).isEqualTo("1");
            assertThat(words.of(id, "plot_banned")).isEqualTo("1");
            assertThat(words.of(id, "plot_rating")).isEqualTo("4.0");
            assertThat(words.of(id, "plot_votes")).isEqualTo("1");
            assertThat(words.of(id, "plot_visits")).isEqualTo("7");
            assertThat(words.of(id, "plot_age_days")).isEqualTo("20");
        }

        @Test
        @DisplayName("shows the note its owner pinned, and nothing when none is pinned")
        void showsThePinnedNote() {
            plots.given(Plot.claimedBy(id, owner, CLAIMED));

            assertThat(words.of(id, "plot_note"))
                    .describedAs("empty, so a sign drops the line rather than drawing it bare")
                    .isEmpty();
            assertThat(words.of(id, "plot_note_author")).isEmpty();

            pinned.put(id, new PlotWords.Pinned("The arches are wonderful", "Mehmet"));

            assertThat(words.of(id, "plot_note")).isEqualTo("The arches are wonderful");
            assertThat(words.of(id, "plot_note_author")).isEqualTo("Mehmet");
        }

        @Test
        @DisplayName("a note is filled last, so one that spells another word's name stays as written")
        void theNoteIsFilledLast() {
            assertThat(words.names())
                    .describedAs("a sign fills its words in this order, so the visitor's own text comes last")
                    .endsWith("plot_note");
        }

        @Test
        @DisplayName("writes its tags in one order, separated the same way everywhere")
        void writesItsTags() {
            Plot plot = Plot.claimedBy(id, owner, CLAIMED);
            plots.given(plot.withListing(
                    plot.listing().withTag(new PlotTag("redstone")).withTag(new PlotTag("medieval"))));

            assertThat(words.of(id, "plot_tags")).isEqualTo("medieval, redstone");
        }

        @Test
        @DisplayName("writes what it has been tipped in every money anybody tipped it in")
        void writesWhatItWasTipped() {
            plots.given(Plot.claimedBy(id, owner, CLAIMED));
            tips.given(
                    id,
                    new com.uxplima.plots.domain.Money(
                            new com.uxplima.plots.domain.CurrencyId("diamonds"), new java.math.BigDecimal("12")),
                    new com.uxplima.plots.domain.Money(
                            new com.uxplima.plots.domain.CurrencyId("coins"), new java.math.BigDecimal("500")));

            // Requirement seventy two: the total is shown on the plot. Every money and never a sum of
            // them: there is no exchange rate in this plugin and a line that added two together would be
            // inventing one on a sign.
            assertThat(words.of(id, "plot_tips")).contains("12").contains("500");
        }

        @Test
        @DisplayName("says nothing about tips on a plot nobody has tipped, rather than a nought")
        void saysNothingAboutAnUntippedPlot() {
            plots.given(Plot.claimedBy(id, owner, CLAIMED));

            // A line about tips is dropped on a plot nobody has tipped. Nought reads as a build people
            // saw and did not think much of, which is a different thing from one nobody has found.
            assertThat(words.of(id, "plot_tips")).isEmpty();
        }

        @Test
        @DisplayName("says nothing rather than nought out of five when nobody has rated it")
        void saysNothingAboutAnUnratedPlot() {
            plots.given(Plot.claimedBy(id, owner, CLAIMED));

            // Nought out of five reads as bad. An unrated plot is unseen, which is the opposite thing, and
            // a placeholder cannot know the reader's language well enough to write a word for it.
            assertThat(words.of(id, "plot_rating")).isEmpty();
            assertThat(words.of(id, "plot_votes")).isEqualTo("0");
        }
    }

    @Nested
    @DisplayName("a free plot")
    final class Free {

        @Test
        @DisplayName("still says where it is, because the panel is drawn on free plots too")
        void saysWhereItIs() {
            assertThat(words.of(id, "plot_id")).isEqualTo("creative:3;4");
            assertThat(words.of(id, "plot_world")).isEqualTo("creative");
        }

        @Test
        @DisplayName("says nothing about a claim it does not have")
        void saysNothingAboutAClaim() {
            for (String name : words.names()) {
                if (PlotWords.WITHOUT_A_CLAIM.contains(name)) {
                    continue;
                }
                assertThat(words.of(id, name)).describedAs("%s", name).isEmpty();
            }
        }
    }

    @Test
    @DisplayName("answers nothing for a name it does not know, rather than throwing at a scoreboard")
    void answersNothingForAnUnknownName() {
        plots.given(Plot.claimedBy(id, owner, CLAIMED));

        assertThat(words.of(id, "plot_vibes")).isEmpty();
    }

    /** The three stores, in maps. A card is built from all three, so a fake of one would say nothing. */
    private static final class InMemoryPlots implements PlotRepository {

        private final java.util.Map<PlotId, Plot> rows = new java.util.LinkedHashMap<>();

        void given(Plot plot) {
            rows.put(plot.id(), plot);
        }

        @Override
        public Optional<Plot> find(PlotId plot) {
            return Optional.ofNullable(rows.get(plot));
        }

        @Override
        public java.util.List<com.uxplima.plots.domain.Plot> named(String name) {

            return java.util.List.of();
        }

        @Override
        public List<Plot> all() {
            return List.copyOf(rows.values());
        }

        @Override
        public List<Plot> ownedBy(UUID who) {
            return List.of();
        }

        @Override
        public int countIn(UUID who, String world) {
            return 0;
        }

        @Override
        public int countEverywhere(UUID who) {
            return 0;
        }

        @Override
        public void save(Plot plot) {
            rows.put(plot.id(), plot);
        }

        @Override
        public void delete(PlotId plot) {
            rows.remove(plot);
        }
    }

    private static final class InMemoryRatings implements RatingRepository {

        private final List<Rating> rows = new java.util.ArrayList<>();

        void given(Rating rating) {
            rows.add(rating);
        }

        @Override
        public Optional<Rating> find(PlotId plot, UUID voter) {
            return rows.stream()
                    .filter(rating ->
                            rating.plot().equals(plot) && rating.voter().equals(voter))
                    .findFirst();
        }

        @Override
        public List<Rating> of(PlotId plot) {
            return rows.stream().filter(rating -> rating.plot().equals(plot)).toList();
        }

        @Override
        public void save(Rating rating) {
            rows.add(rating);
        }

        @Override
        public void forget(PlotId plot) {
            rows.removeIf(rating -> rating.plot().equals(plot));
        }
    }

    private static final class InMemoryVisits implements VisitRepository {

        private final java.util.Map<PlotId, Integer> rows = new java.util.LinkedHashMap<>();

        void given(PlotId plot, int visitors) {
            rows.put(plot, visitors);
        }

        @Override
        public void record(PlotId plot, UUID visitor, Instant when) {
            rows.merge(plot, 1, Integer::sum);
        }

        @Override
        public java.util.List<java.time.Instant> lastVisitsTo(PlotId plot) {

            return java.util.List.of();
        }

        @Override
        public int visitorsOf(PlotId plot) {
            return rows.getOrDefault(plot, 0);
        }

        @Override
        public Optional<Instant> lastVisit(PlotId plot, UUID visitor) {
            return Optional.empty();
        }

        @Override
        public void forget(PlotId plot) {
            rows.remove(plot);
        }
    }

    /**
     * What a plot has been tipped, per currency, which is nothing until a case says otherwise.
     *
     * <p>Per currency and never added together, because there is no exchange rate in this plugin and a
     * line on a sign that summed two moneys would be inventing one.
     */
    private static final class InMemoryTips implements com.uxplima.plots.application.port.TipRepository {

        private final java.util.Map<PlotId, List<com.uxplima.plots.domain.Money>> rows = new java.util.HashMap<>();

        void given(PlotId plot, com.uxplima.plots.domain.Money... amounts) {
            rows.put(plot, List.of(amounts));
        }

        @Override
        public List<com.uxplima.plots.domain.Money> of(PlotId plot) {
            return rows.getOrDefault(plot, List.of());
        }

        @Override
        public void add(PlotId plot, com.uxplima.plots.domain.Money amount) {
            throw new UnsupportedOperationException("nothing here tips");
        }

        @Override
        public void forget(PlotId plot) {
            throw new UnsupportedOperationException("nothing here forgets");
        }
    }

    private static final class NoResults implements com.uxplima.plots.application.port.ContestResultRepository {

        @Override
        public List<com.uxplima.plots.domain.contest.ContestResult> of(String contest) {
            return List.of();
        }

        @Override
        public boolean settled(String contest, java.time.Instant since) {
            return false;
        }

        @Override
        public Optional<com.uxplima.plots.domain.contest.ContestResult> honourOf(PlotId plot) {
            return Optional.empty();
        }

        @Override
        public List<com.uxplima.plots.domain.contest.ContestResult> placesOf(PlotId plot) {
            return List.of();
        }

        @Override
        public void save(List<com.uxplima.plots.domain.contest.ContestResult> places) {
            throw new UnsupportedOperationException("nothing here settles a contest");
        }
    }
}
