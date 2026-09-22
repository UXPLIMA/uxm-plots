package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.TrustGrade;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Who may change who may do what.
 *
 * <p>These are the rules that decide whether an owner can lose their plot to somebody they trusted. The
 * cases below are every way a member with settings could reach past what the owner meant to give them.
 */
final class MembershipTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private final UUID owner = UUID.randomUUID();
    private final UUID manager = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final PlotId id = PlotId.of("creative", 1, 1);

    private final FakePlotRepository plots = new FakePlotRepository();
    private final GrantTrust grant = new GrantTrust(plots);
    private final RevokeTrust revoke = new RevokeTrust(plots);
    /** Who holds the node that reads every plot, which the tests below set when they mean to. */
    private final java.util.Set<UUID> staff = new java.util.HashSet<>();

    /** Who was put out of which plot, as the ban asked. */
    private final java.util.List<String> putOut = new java.util.ArrayList<>();

    private final BanFromPlot ban =
            new BanFromPlot(plots, staff::contains, (who, where) -> putOut.add(who + "/" + where));
    private final LiftBan lift = new LiftBan(plots);
    private final RenamePlot rename = new RenamePlot(plots);

    private Plot given(Plot plot) {
        plots.given(plot);
        return plot;
    }

    private Plot plot() {
        return Plot.claimedBy(id, owner, NOW);
    }

    @Nested
    @DisplayName("granting")
    final class Granting {

        @Test
        @DisplayName("the owner gives exactly the grades they named")
        void theOwnerGivesWhatTheyNamed() {
            given(plot());

            GrantTrust.Outcome outcome = grant.run(owner, id, friend, Set.of(TrustGrade.BUILD));

            assertThat(outcome).isInstanceOf(GrantTrust.Outcome.Granted.class);
            assertThat(plots.find(id).orElseThrow().gradesOf(friend)).containsExactly(TrustGrade.BUILD);
        }

        @Test
        @DisplayName("a member with settings may grant, and a member with build may not")
        void onlySettingsMayGrant() {
            given(plot().withMember(manager, Set.of(TrustGrade.SETTINGS)).withMember(friend, Set.of(TrustGrade.BUILD)));

            assertThat(grant.run(manager, id, stranger, Set.of(TrustGrade.BUILD)))
                    .isInstanceOf(GrantTrust.Outcome.Granted.class);
            assertThat(grant.run(friend, id, stranger, Set.of(TrustGrade.BUILD)))
                    .isInstanceOf(GrantTrust.Outcome.NotAllowed.class);
        }

        @Test
        @DisplayName("a member with settings cannot hand out settings, because that is how an owner loses a plot")
        void onlyTheOwnerHandsOutSettings() {
            given(plot().withMember(manager, Set.of(TrustGrade.SETTINGS)));

            assertThat(grant.run(manager, id, stranger, Set.of(TrustGrade.SETTINGS)))
                    .isInstanceOf(GrantTrust.Outcome.OwnerOnlyGrade.class);
            assertThat(grant.run(owner, id, stranger, Set.of(TrustGrade.SETTINGS)))
                    .isInstanceOf(GrantTrust.Outcome.Granted.class);
        }

        @Test
        @DisplayName("trusting a banned player is refused rather than saying two things at once")
        void abannedPlayerCannotBeTrusted() {
            given(plot().withBan(stranger));

            assertThat(grant.run(owner, id, stranger, Set.of(TrustGrade.BUILD)))
                    .isInstanceOf(GrantTrust.Outcome.Banned.class);
            assertThat(plots.writes).isZero();
        }

        @Test
        @DisplayName("the owner cannot be trusted on their own plot")
        void theOwnerIsNotAMember() {
            given(plot());

            assertThat(grant.run(owner, id, owner, Set.of(TrustGrade.BUILD)))
                    .isInstanceOf(GrantTrust.Outcome.TheOwner.class);
        }

        @Test
        @DisplayName("an unclaimed plot has nobody to trust anybody on")
        void anUnclaimedPlotRefuses() {
            assertThat(grant.run(owner, id, friend, Set.of(TrustGrade.BUILD)))
                    .isEqualTo(new GrantTrust.Outcome.NotClaimed(id));
        }
    }

    @Nested
    @DisplayName("revoking")
    final class Revoking {

        @Test
        @DisplayName("takes them off the list")
        void ittakesThemOff() {
            given(plot().withMember(friend, Set.of(TrustGrade.BUILD)));

            assertThat(revoke.run(owner, id, friend)).isInstanceOf(RevokeTrust.Outcome.Revoked.class);
            assertThat(plots.find(id).orElseThrow().isMember(friend)).isFalse();
        }

        @Test
        @DisplayName("says so when they were never on it")
        void itsaysSoWhenTheyWereNeverThere() {
            given(plot());

            assertThat(revoke.run(owner, id, friend)).isInstanceOf(RevokeTrust.Outcome.NotAMember.class);
            assertThat(plots.writes).isZero();
        }

        @Test
        @DisplayName("a member with settings cannot remove another member with settings")
        void managersCannotRemoveEachOther() {
            UUID other = UUID.randomUUID();
            given(plot().withMember(manager, Set.of(TrustGrade.SETTINGS))
                    .withMember(other, Set.of(TrustGrade.SETTINGS)));

            assertThat(revoke.run(manager, id, other)).isInstanceOf(RevokeTrust.Outcome.OwnerOnly.class);
            assertThat(revoke.run(owner, id, other)).isInstanceOf(RevokeTrust.Outcome.Revoked.class);
        }
    }

    @Nested
    @DisplayName("banning")
    final class Banning {

        @Test
        @DisplayName("only the owner decides who is not welcome")
        void onlyTheOwnerBans() {
            given(plot().withMember(manager, Set.of(TrustGrade.SETTINGS)));

            assertThat(ban.run(manager, id, stranger)).isInstanceOf(BanFromPlot.Outcome.NotTheOwner.class);
            assertThat(ban.run(owner, id, stranger)).isInstanceOf(BanFromPlot.Outcome.Banned.class);
        }

        @Test
        @DisplayName("a ban puts them out, and a ban refused puts nobody out")
        void abanPutsThemOut() {
            given(plot());

            assertThat(ban.run(manager, id, stranger)).isInstanceOf(BanFromPlot.Outcome.NotTheOwner.class);
            assertThat(putOut)
                    .describedAs("a ban that did not happen moves nobody")
                    .isEmpty();

            ban.run(owner, id, stranger);
            assertThat(putOut)
                    .describedAs("requirement twelve: a ban keeps a player out, including one standing inside")
                    .containsExactly(stranger + "/" + id);
        }

        @Test
        @DisplayName("a ban takes every grade they had")
        void abanTakesEveryGrade() {
            given(plot().withMember(friend, TrustGrade.ALL));

            ban.run(owner, id, friend);

            Plot after = plots.find(id).orElseThrow();
            assertThat(after.isBanned(friend)).isTrue();
            assertThat(after.isMember(friend)).isFalse();
            assertThat(after.may(friend, TrustGrade.BUILD)).isFalse();
        }

        @Test
        @DisplayName("banning twice says so rather than writing again")
        void banningTwiceSaysSo() {
            given(plot().withBan(stranger));

            assertThat(ban.run(owner, id, stranger)).isInstanceOf(BanFromPlot.Outcome.AlreadyBanned.class);
        }

        @Test
        @DisplayName("an owner may not shut out somebody who reads every plot")
        void theownerMayNotBanStaff() {
            // The ban never kept them out: the access layer asks for the node before it asks about a ban.
            // What it did was write a moderator's name onto the plot's banned list and tell the owner it
            // had worked, which an owner who does not want to be moderated can do to every one of them.
            given(Plot.claimedBy(id, owner, NOW));
            staff.add(stranger);

            assertThat(ban.run(owner, id, stranger)).isInstanceOf(BanFromPlot.Outcome.TheyAreStaff.class);
            assertThat(plots.find(id).orElseThrow().isBanned(stranger)).isFalse();
            assertThat(plots.writes).isZero();
        }

        @Test
        @DisplayName("lifting a ban gives no grade back")
        void liftingGivesNothingBack() {
            given(plot().withMember(friend, TrustGrade.ALL).withBan(friend));

            assertThat(lift.run(owner, id, friend)).isInstanceOf(LiftBan.Outcome.Lifted.class);
            Plot after = plots.find(id).orElseThrow();
            assertThat(after.isBanned(friend)).isFalse();
            assertThat(after.may(friend, TrustGrade.BUILD)).isFalse();
        }

        @Test
        @DisplayName("lifting a ban nobody has says so")
        void liftingWhatIsNotThereSaysSo() {
            given(plot());

            assertThat(lift.run(owner, id, stranger)).isInstanceOf(LiftBan.Outcome.NotBanned.class);
        }
    }

    @Nested
    @DisplayName("naming")
    final class Naming {

        @Test
        @DisplayName("a member with settings may name the plot, because a name is a setting")
        void amanagerMayName() {
            given(plot().withMember(manager, Set.of(TrustGrade.SETTINGS)));

            assertThat(rename.run(manager, id, PlotName.of("Sky Castle", 32)))
                    .isInstanceOf(RenamePlot.Outcome.Renamed.class);
            assertThat(plots.find(id).orElseThrow().displayName())
                    .map(PlotName::value)
                    .contains("Sky Castle");
        }

        @Test
        @DisplayName("a member with build may not")
        void abuilderMayNot() {
            given(plot().withMember(friend, Set.of(TrustGrade.BUILD)));

            assertThat(rename.run(friend, id, PlotName.of("Mine", 32)))
                    .isInstanceOf(RenamePlot.Outcome.NotAllowed.class);
        }

        @Test
        @DisplayName("a name can be taken off again")
        void anameCanBeTakenOff() {
            given(plot().renamedTo(PlotName.of("Sky", 32)));

            assertThat(rename.run(owner, id, null)).isInstanceOf(RenamePlot.Outcome.Renamed.class);
            assertThat(plots.find(id).orElseThrow().displayName()).isEmpty();
        }
    }
}
