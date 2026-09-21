package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * How a plot presents itself: the gate, the gallery and the words it wears.
 *
 * <p>The cases below are the ones where two answers could reasonably fight. A banned player on an open
 * plot. An owner on their own closed plot. A tag added twice. And the order tags come back in, which is
 * not a detail: a lore line that shuffles between restarts reads as a rendering defect.
 */
final class PlotListingTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 1, 2);

    private final PlotTag medieval = new PlotTag("medieval");
    private final PlotTag redstone = new PlotTag("redstone");
    private final PlotTag farm = new PlotTag("farm");

    @Nested
    @DisplayName("a tag")
    final class Tags {

        @Test
        @DisplayName("is lowercase letters, digits and hyphens, and nothing else")
        void readsWhatLooksLikeATag() {
            assertThat(PlotTag.parse("pixel-art")).contains(new PlotTag("pixel-art"));
            assertThat(PlotTag.parse("  Medieval  ")).contains(medieval);
            assertThat(PlotTag.parse("build 2")).isEmpty();
            assertThat(PlotTag.parse("<red>")).isEmpty();
            assertThat(PlotTag.parse("")).isEmpty();
        }

        @Test
        @DisplayName("does not start or end with a hyphen, which reads as a typo and sorts before everything")
        void refusesALeadingOrTrailingHyphen() {
            assertThat(PlotTag.parse("-farm")).isEmpty();
            assertThat(PlotTag.parse("farm-")).isEmpty();
        }

        @Test
        @DisplayName("is not longer than a lore line beside three others")
        void refusesOneTooLong() {
            String tooLong = "a".repeat(PlotTag.MAX_LENGTH + 1);
            assertThat(PlotTag.parse(tooLong)).isEmpty();
            assertThatThrownBy(() -> new PlotTag(tooLong)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("what a plot wears")
    final class Worn {

        @Test
        @DisplayName("comes back in one order however it was put on")
        void keepsOneOrder() {
            PlotListing forwards =
                    PlotListing.DEFAULT.withTag(medieval).withTag(redstone).withTag(farm);
            PlotListing backwards =
                    PlotListing.DEFAULT.withTag(farm).withTag(redstone).withTag(medieval);

            assertThat(List.copyOf(forwards.tags())).containsExactly(farm, medieval, redstone);
            assertThat(List.copyOf(forwards.tags())).isEqualTo(List.copyOf(backwards.tags()));
        }

        @Test
        @DisplayName("is the same listing when a tag it already wears is added again")
        void addsNothingTwice() {
            PlotListing once = PlotListing.DEFAULT.withTag(medieval);

            assertThat(once.withTag(medieval)).isSameAs(once);
            assertThat(once.withoutTag(redstone)).isSameAs(once);
        }

        @Test
        @DisplayName("answers whether every tag of a filter is worn")
        void answersAFilterOverSeveral() {
            PlotListing both = PlotListing.DEFAULT.withTag(medieval).withTag(farm);

            assertThat(both.wearsAll(Set.of(medieval, farm))).isTrue();
            assertThat(both.wearsAll(Set.of(medieval, redstone))).isFalse();
            assertThat(both.wearsAll(Set.of())).isTrue();
        }
    }

    @Nested
    @DisplayName("who may come")
    final class Gate {

        @Test
        @DisplayName("is everybody on an open plot")
        void opensToEverybody() {
            assertThat(plotWith(VisitPolicy.OPEN).admits(stranger)).isTrue();
        }

        @Test
        @DisplayName("is the owner and the members on a trusted plot")
        void opensToTheOnesWhoBuildThere() {
            Plot plot = plotWith(VisitPolicy.TRUSTED).withMember(friend, Set.of(TrustGrade.BUILD));

            assertThat(plot.admits(owner)).isTrue();
            assertThat(plot.admits(friend)).isTrue();
            assertThat(plot.admits(stranger)).isFalse();
        }

        @Test
        @DisplayName("is the owner alone on a closed plot, whoever else builds there")
        void closesToEverybodyElse() {
            Plot plot = plotWith(VisitPolicy.CLOSED).withMember(friend, Set.of(TrustGrade.BUILD));

            assertThat(plot.admits(owner)).isTrue();
            assertThat(plot.admits(friend)).isFalse();
        }

        @Test
        @DisplayName("is never a banned player, whatever the policy says")
        void refusesABannedPlayerOnAnOpenPlot() {
            Plot plot = plotWith(VisitPolicy.OPEN).withBan(stranger);

            assertThat(plot.admits(stranger)).isFalse();
        }
    }

    @Nested
    @DisplayName("the gallery")
    final class Gallery {

        @Test
        @DisplayName("shows a plot until its owner hides it, whatever the gate says")
        void separatesHidingFromClosing() {
            Plot closed = plotWith(VisitPolicy.CLOSED);

            assertThat(closed.listing().listed()).isTrue();
            assertThat(closed.withListing(closed.listing().withHidden(true))
                            .listing()
                            .listed())
                    .isFalse();
        }
    }

    private Plot plotWith(VisitPolicy policy) {
        Plot plot = Plot.claimedBy(id, owner, NOW);
        return plot.withListing(plot.listing().withPolicy(policy));
    }
}
