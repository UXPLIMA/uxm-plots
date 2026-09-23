package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.uxplima.plots.application.port.FeaturedRepository;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotListing;
import com.uxplima.plots.domain.PlotScore;
import com.uxplima.plots.domain.gallery.Featured;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.plots.domain.gallery.Showcase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The gallery's two rows.
 *
 * <p>What is worth testing is not that a build can be put in a row. It is the four rules that make the
 * feature honest: a row that has run out stops showing without anything sweeping, the paid row has no
 * order anybody can buy their way to the top of, a row that is full refuses, and a build whose plot was
 * given back is not drawn while the record of who paid for it stays.
 */
final class FeaturePlotsTest {

    private static final Instant NOW = Instant.parse("2026-09-22T12:00:00Z");

    private static final UUID STAFF = UUID.nameUUIDFromBytes("staff".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    private static final FeaturePlots.Rules RULES = new FeaturePlots.Rules(
            2, 2, Duration.ofHours(24L), new Money(new CurrencyId("coins"), BigDecimal.valueOf(100L)));

    private final List<Featured> rows = new ArrayList<>();
    private final List<GalleryCard> cards = new ArrayList<>();

    private Instant now = NOW;

    private FeaturePlots featuring() {
        return new FeaturePlots(store(), () -> List.copyOf(cards), () -> RULES, Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("a place bought from any square of a merged build is the build's, drawn and not bought twice")
    void aMergeIsSponsoredWhole() {
        card("creative", 0, 0);
        PlotId root = plot("creative", 0, 0);
        PlotId member = plot("creative", 1, 0);
        FeaturePlots featuring = new FeaturePlots(
                store(),
                () -> List.copyOf(cards),
                () -> RULES,
                Clock.fixed(now, ZoneOffset.UTC),
                square -> square.equals(member) ? root : square);

        featuring.put(member, Showcase.SPONSORED, STAFF);

        assertThat(featuring.row(Showcase.SPONSORED, () -> 0.0d))
                .describedAs("paid for from the other square, and drawn as the build it is")
                .hasSize(1);
        assertThat(featuring.put(root, Showcase.SPONSORED, STAFF))
                .describedAs("the same build, not a second place for it")
                .isInstanceOf(FeaturePlots.Outcome.AlreadyThere.class);
    }

    @Test
    @DisplayName("a build the staff pinned is drawn in the pinned row")
    void apinnedBuildIsDrawn() {
        card("creative", 0, 0);
        FeaturePlots featuring = featuring();

        assertThat(featuring.put(plot("creative", 0, 0), Showcase.PINNED, STAFF))
                .isInstanceOf(FeaturePlots.Outcome.Showing.class);

        assertThat(featuring.row(Showcase.PINNED, () -> 0.0d)).hasSize(1);
        assertThat(featuring.row(Showcase.SPONSORED, () -> 0.0d))
                .describedAs("the two rows are two rows: nothing in one appears in the other")
                .isEmpty();
    }

    @Test
    @DisplayName("a sponsorship that has run out stops showing, and nothing had to sweep")
    void alapsedSponsorshipStopsShowing() {
        card("creative", 0, 0);
        FeaturePlots featuring = featuring();
        featuring.put(plot("creative", 0, 0), Showcase.SPONSORED, STAFF);

        assertThat(featuring().row(Showcase.SPONSORED, () -> 0.0d)).hasSize(1);

        now = NOW.plus(Duration.ofHours(25L));

        assertThat(featuring().row(Showcase.SPONSORED, () -> 0.0d))
                .describedAs("a stored flag would be wrong between the moment it runs out and the moment"
                        + " a sweep gets to it, which is exactly the moment somebody paid for")
                .isEmpty();
        assertThat(rows)
                .describedAs("and the record of who paid for what is still there, because an operator"
                        + " asking about last month is asking a question a sweep would have deleted")
                .hasSize(1);
    }

    @Test
    @DisplayName("a pinned build has no end, so it is still there a decade later")
    void apinnedBuildHasNoEnd() {
        card("creative", 0, 0);
        featuring().put(plot("creative", 0, 0), Showcase.PINNED, STAFF);

        now = NOW.plus(Duration.ofDays(3650L));

        assertThat(featuring().row(Showcase.PINNED, () -> 0.0d)).hasSize(1);
    }

    @Test
    @DisplayName("a full row refuses rather than growing")
    void afullRowRefuses() {
        card("creative", 0, 0);
        card("creative", 1, 0);
        card("creative", 2, 0);
        FeaturePlots featuring = featuring();
        featuring.put(plot("creative", 0, 0), Showcase.SPONSORED, STAFF);
        featuring.put(plot("creative", 1, 0), Showcase.SPONSORED, STAFF);

        assertThat(featuring.put(plot("creative", 2, 0), Showcase.SPONSORED, STAFF))
                .isInstanceOf(FeaturePlots.Outcome.RowIsFull.class);
        assertThat(featuring.freeIn(Showcase.SPONSORED)).isZero();
    }

    @Test
    @DisplayName("the same build cannot take two places in one row")
    void thesameBuildTakesOnePlace() {
        card("creative", 0, 0);
        FeaturePlots featuring = featuring();
        featuring.put(plot("creative", 0, 0), Showcase.SPONSORED, STAFF);

        assertThat(featuring.put(plot("creative", 0, 0), Showcase.SPONSORED, STAFF))
                .isInstanceOf(FeaturePlots.Outcome.AlreadyThere.class);
    }

    @Test
    @DisplayName("a row the operator turned off takes nothing, whatever anybody pays")
    void arowThatIsOffTakesNothing() {
        card("creative", 0, 0);
        FeaturePlots off = new FeaturePlots(
                store(),
                () -> List.copyOf(cards),
                () -> new FeaturePlots.Rules(0, 0, Duration.ofHours(24L), null),
                Clock.fixed(now, ZoneOffset.UTC));

        assertThat(off.put(plot("creative", 0, 0), Showcase.PINNED, STAFF))
                .isInstanceOf(FeaturePlots.Outcome.RowIsOff.class);
        assertThat(off.row(Showcase.PINNED, () -> 0.0d)).isEmpty();
    }

    @Test
    @DisplayName("the paid row is shuffled, so nobody can buy the top of it")
    void thepaidRowIsShuffled() {
        card("creative", 0, 0);
        card("creative", 1, 0);
        FeaturePlots featuring = featuring();
        featuring.put(plot("creative", 0, 0), Showcase.SPONSORED, STAFF);
        now = NOW.plusSeconds(60L);
        featuring().put(plot("creative", 1, 0), Showcase.SPONSORED, STAFF);

        List<GalleryCard> asBought = featuring().row(Showcase.SPONSORED, () -> 0.0d);
        List<GalleryCard> shuffled = featuring().row(Showcase.SPONSORED, () -> 0.99d);

        assertThat(asBought).hasSize(2);
        assertThat(shuffled)
                .describedAs("every order is a ranking to whoever is last in it, and this row must not be"
                        + " a ranking: the only way to be first is to be lucky on this draw")
                .containsExactly(asBought.get(1), asBought.get(0));
    }

    @Test
    @DisplayName("a build whose plot was given back is not drawn, and the record of who paid stays")
    void agivenBackBuildIsNotDrawn() {
        card("creative", 0, 0);
        FeaturePlots featuring = featuring();
        featuring.put(plot("creative", 0, 0), Showcase.SPONSORED, STAFF);
        cards.clear();

        assertThat(featuring().row(Showcase.SPONSORED, () -> 0.0d)).isEmpty();
        assertThat(rows).hasSize(1);
    }

    @Test
    @DisplayName("a row never draws more than the places the operator wrote")
    void arowDrawsNoMoreThanItsPlaces() {
        for (int at = 0; at < 5; at++) {
            card("creative", at, 0);
            rows.add(new Featured(plot("creative", at, 0), Showcase.PINNED, STAFF, NOW, NOW.plus(Duration.ofDays(1L))));
        }

        assertThat(featuring().row(Showcase.PINNED, () -> 0.0d))
                .describedAs("an operator who narrows a row must not find it still drawing what it drew"
                        + " when it was wider")
                .hasSize(2);
    }

    private void card(String world, int x, int z) {
        cards.add(new GalleryCard(
                plot(world, x, z), STAFF, "somebody", null, PlotListing.DEFAULT, NOW, PlotScore.NONE, 0, Map.of()));
    }

    private static PlotId plot(String world, int x, int z) {
        return new PlotId(world, new PlotCoordinates(x, z));
    }

    private FeaturedRepository store() {
        return new FeaturedRepository() {

            @Override
            public List<Featured> all() {
                return List.copyOf(rows);
            }

            @Override
            public void put(Featured featured) {
                rows.removeIf(one -> one.plot().equals(featured.plot()) && one.row() == featured.row());
                rows.add(featured);
            }

            @Override
            public void take(PlotId plot, Showcase row) {
                rows.removeIf(one -> one.plot().equals(plot) && one.row() == row);
            }
        };
    }
}
