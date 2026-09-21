package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.personality.Personality;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Who may do what, which is the rule every protection listener reads. The cases below are the ones where
 * two answers could reasonably fight: an owner who is also a member, a member who is also banned, and a
 * sale that carries a member list across.
 */
final class PlotTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 1, 2);
    private final Plot plot = Plot.claimedBy(id, owner, NOW);

    @Nested
    @DisplayName("a plot the moment it is claimed")
    final class WhenClaimed {

        @Test
        @DisplayName("has an owner, no name, nobody trusted and nobody banned")
        void hasAnOwnerAndNothingElse() {
            assertThat(plot.owner()).isEqualTo(owner);
            assertThat(plot.displayName()).isEmpty();
            assertThat(plot.members()).isEmpty();
            assertThat(plot.banned()).isEmpty();
            assertThat(plot.claimedAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("gives the owner every grade without listing them")
        void theOwnerHoldsEverything() {
            for (TrustGrade grade : TrustGrade.values()) {
                assertThat(plot.may(owner, grade)).describedAs(grade.key()).isTrue();
            }
            assertThat(plot.gradesOf(owner)).isEqualTo(TrustGrade.ALL);
            assertThat(plot.isMember(owner)).isFalse();
        }

        @Test
        @DisplayName("gives a stranger nothing")
        void astrangerHoldsNothing() {
            for (TrustGrade grade : TrustGrade.values()) {
                assertThat(plot.may(stranger, grade)).describedAs(grade.key()).isFalse();
            }
            assertThat(plot.gradesOf(stranger)).isEmpty();
        }
    }

    @Nested
    @DisplayName("the member list")
    final class Members {

        @Test
        @DisplayName("a grade granted is the only grade held")
        void agradeGrantedIsTheOnlyOneHeld() {
            Plot trusted = plot.withMember(friend, Set.of(TrustGrade.BUILD));

            assertThat(trusted.may(friend, TrustGrade.BUILD)).isTrue();
            assertThat(trusted.may(friend, TrustGrade.CONTAINER)).isFalse();
            assertThat(trusted.may(friend, TrustGrade.SETTINGS)).isFalse();
        }

        @Test
        @DisplayName("a grant replaces what they had rather than adding to it")
        void agrantReplaces() {
            Plot trusted = plot.withMember(friend, Set.of(TrustGrade.BUILD, TrustGrade.CONTAINER))
                    .withMember(friend, Set.of(TrustGrade.INTERACT));

            assertThat(trusted.gradesOf(friend)).containsExactly(TrustGrade.INTERACT);
        }

        @Test
        @DisplayName("granting nothing takes them off the list")
        void grantingNothingRemovesThem() {
            Plot trusted = plot.withMember(friend, Set.of(TrustGrade.BUILD)).withMember(friend, Set.of());

            assertThat(trusted.isMember(friend)).isFalse();
            assertThat(trusted.members()).isEmpty();
        }

        @Test
        @DisplayName("the owner cannot be a member of their own plot")
        void theOwnerCannotBeAMember() {
            assertThatThrownBy(() -> plot.withMember(owner, Set.of(TrustGrade.BUILD)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new Plot(
                            id,
                            owner,
                            null,
                            NOW,
                            Map.of(owner, TrustGrade.ALL),
                            Set.of(),
                            Map.of(),
                            PlotListing.DEFAULT,
                            Personality.PLAIN))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("a member holding no grade at all is refused rather than stored as a row saying nothing")
        void anEmptyGrantIsNotARow() {
            assertThatThrownBy(() -> new Plot(
                            id,
                            owner,
                            null,
                            NOW,
                            Map.of(friend, Set.of()),
                            Set.of(),
                            Map.of(),
                            PlotListing.DEFAULT,
                            Personality.PLAIN))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("a ban")
    final class Bans {

        @Test
        @DisplayName("beats every grade they were holding")
        void abanBeatsEveryGrade() {
            Plot banned = plot.withMember(friend, TrustGrade.ALL).withBan(friend);

            for (TrustGrade grade : TrustGrade.values()) {
                assertThat(banned.may(friend, grade)).describedAs(grade.key()).isFalse();
            }
            assertThat(banned.isBanned(friend)).isTrue();
        }

        @Test
        @DisplayName("takes them off the member list, so lifting it gives nothing back")
        void abanTakesThemOffTheList() {
            Plot lifted =
                    plot.withMember(friend, TrustGrade.ALL).withBan(friend).withoutBan(friend);

            assertThat(lifted.isBanned(friend)).isFalse();
            assertThat(lifted.isMember(friend)).isFalse();
            assertThat(lifted.may(friend, TrustGrade.BUILD)).isFalse();
        }

        @Test
        @DisplayName("cannot be put on the owner")
        void theOwnerCannotBeBanned() {
            assertThatThrownBy(() -> plot.withBan(owner)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new Plot(
                            id,
                            owner,
                            null,
                            NOW,
                            Map.of(),
                            Set.of(owner),
                            Map.of(),
                            PlotListing.DEFAULT,
                            Personality.PLAIN))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("a sale")
    final class Sale {

        @Test
        @DisplayName("carries the name, the members and the bans across")
        void itCarriesEverythingAcross() {
            UUID buyer = UUID.randomUUID();
            Plot sold = plot.renamedTo(PlotName.of("Sky Castle", 32))
                    .withMember(friend, Set.of(TrustGrade.BUILD))
                    .withBan(stranger)
                    .ownedBy(buyer, NOW.plusSeconds(60));

            assertThat(sold.owner()).isEqualTo(buyer);
            assertThat(sold.displayName()).map(PlotName::value).contains("Sky Castle");
            assertThat(sold.may(friend, TrustGrade.BUILD)).isTrue();
            assertThat(sold.isBanned(stranger)).isTrue();
            assertThat(sold.claimedAt()).isEqualTo(NOW.plusSeconds(60));
        }

        @Test
        @DisplayName("leaves the seller with nothing, because a seller who could still build is a surprise")
        void thesellerKeepsNothing() {
            UUID buyer = UUID.randomUUID();

            Plot sold = plot.ownedBy(buyer, NOW);

            assertThat(sold.isMember(owner)).isFalse();
            assertThat(sold.may(owner, TrustGrade.BUILD)).isFalse();
        }

        @Test
        @DisplayName("takes the buyer off the member list and off the ban list")
        void thebuyerComesOffBothLists() {
            Plot sold = plot.withMember(friend, Set.of(TrustGrade.BUILD)).ownedBy(friend, NOW);

            assertThat(sold.isMember(friend)).isFalse();
            assertThat(sold.may(friend, TrustGrade.SETTINGS)).isTrue();

            Plot toABannedBuyer = plot.withBan(stranger).ownedBy(stranger, NOW);
            assertThat(toABannedBuyer.isBanned(stranger)).isFalse();
        }
    }

    @Test
    @DisplayName("a name can be put on and taken off again")
    void anameCanBeTakenOffAgain() {
        Plot named = plot.renamedTo(PlotName.of("Sky", 32));
        assertThat(named.displayName()).isPresent();
        assertThat(named.renamedTo(null).displayName()).isEmpty();
    }

    @Test
    @DisplayName("every change hands back a new plot and leaves the old one as it was")
    void everyChangeIsANewPlot() {
        Plot changed = plot.withMember(friend, Set.of(TrustGrade.BUILD));

        assertThat(plot.members()).isEmpty();
        assertThat(changed).isNotSameAs(plot);
    }
}
