package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.VisitPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Changing the gate, the gallery and the tags, and refusing every one of them to the wrong player. */
final class SetListingTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 1, 2);

    private final PlotTag medieval = new PlotTag("medieval");
    private final PlotTag redstone = new PlotTag("redstone");

    private final FakePlotRepository plots = new FakePlotRepository();
    private final SetListing listing = new SetListing(plots);

    @Nested
    @DisplayName("the gate")
    final class Gate {

        @Test
        @DisplayName("moves when the owner says so")
        void movesForTheOwner() {
            plots.given(Plot.claimedBy(id, owner, NOW));

            SetListing.Outcome outcome = listing.policy(owner, id, VisitPolicy.CLOSED);

            assertThat(outcome).isInstanceOf(SetListing.Outcome.Changed.class);
            assertThat(plots.find(id).orElseThrow().listing().policy()).isEqualTo(VisitPolicy.CLOSED);
        }

        @Test
        @DisplayName("moves for somebody trusted with the settings, and not for somebody trusted to build")
        void asksForTheSettingsGrade() {
            plots.given(Plot.claimedBy(id, owner, NOW)
                    .withMember(friend, Set.of(TrustGrade.SETTINGS))
                    .withMember(stranger, Set.of(TrustGrade.BUILD)));

            assertThat(listing.policy(friend, id, VisitPolicy.CLOSED)).isInstanceOf(SetListing.Outcome.Changed.class);
            assertThat(listing.policy(stranger, id, VisitPolicy.OPEN))
                    .isInstanceOf(SetListing.Outcome.NotAllowed.class);
        }

        @Test
        @DisplayName("writes nothing when it is already where it was asked to go")
        void writesNothingForNoChange() {
            plots.given(Plot.claimedBy(id, owner, NOW));

            SetListing.Outcome outcome = listing.policy(owner, id, VisitPolicy.OPEN);

            assertThat(outcome).isInstanceOf(SetListing.Outcome.Unchanged.class);
            assertThat(plots.writes).isZero();
        }

        @Test
        @DisplayName("says so when nobody owns the plot")
        void refusesAnUnclaimedPlot() {
            assertThat(listing.policy(owner, id, VisitPolicy.CLOSED)).isInstanceOf(SetListing.Outcome.NotClaimed.class);
            assertThat(plots.writes).isZero();
        }
    }

    @Nested
    @DisplayName("a tag")
    final class Tags {

        @Test
        @DisplayName("goes on the first time and comes off the second")
        void togglesOnTheSameWord() {
            plots.given(Plot.claimedBy(id, owner, NOW));

            listing.toggleTag(owner, id, medieval, 4);
            assertThat(plots.find(id).orElseThrow().listing().wears(medieval)).isTrue();

            listing.toggleTag(owner, id, medieval, 4);
            assertThat(plots.find(id).orElseThrow().listing().wears(medieval)).isFalse();
        }

        @Test
        @DisplayName("is refused when the plot already wears as many as it may")
        void refusesOnePastTheLimit() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            listing.toggleTag(owner, id, medieval, 1);

            SetListing.Outcome outcome = listing.toggleTag(owner, id, redstone, 1);

            assertThat(outcome).isInstanceOf(SetListing.Outcome.TooManyTags.class);
            assertThat(plots.find(id).orElseThrow().listing().wears(redstone)).isFalse();
        }

        @Test
        @DisplayName("still comes off when the plot is full, or a full plot could never change its mind")
        void takesOneOffAtTheLimit() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            listing.toggleTag(owner, id, medieval, 1);

            SetListing.Outcome outcome = listing.toggleTag(owner, id, medieval, 1);

            assertThat(outcome).isInstanceOf(SetListing.Outcome.Changed.class);
            assertThat(plots.find(id).orElseThrow().listing().tags()).isEmpty();
        }

        @Test
        @DisplayName("is refused to a stranger, and writes nothing")
        void refusesAStranger() {
            plots.given(Plot.claimedBy(id, owner, NOW));

            assertThat(listing.toggleTag(stranger, id, medieval, 4)).isInstanceOf(SetListing.Outcome.NotAllowed.class);
            assertThat(plots.writes).isZero();
        }
    }

    @Nested
    @DisplayName("hiding a plot")
    final class Hiding {

        @Test
        @DisplayName("leaves the gate where it was")
        void touchesNothingElse() {
            plots.given(Plot.claimedBy(id, owner, NOW));
            listing.policy(owner, id, VisitPolicy.TRUSTED);

            listing.hidden(owner, id, true);

            Plot after = plots.find(id).orElseThrow();
            assertThat(after.listing().hidden()).isTrue();
            assertThat(after.listing().policy()).isEqualTo(VisitPolicy.TRUSTED);
        }
    }
}
