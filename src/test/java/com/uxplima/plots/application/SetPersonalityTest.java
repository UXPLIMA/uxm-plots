package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.plots.domain.personality.Personality;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Choosing what a plot sounds and looks like.
 *
 * <p>The cases below are the ones that decide whether an owner is stuck with what they chose. An operator
 * takes a disc off the catalogue every few months, and a plugin that refused to take it off the plots still
 * playing it would leave every one of those owners with something they cannot remove and nobody can
 * explain. That is the test worth having here.
 */
final class SetPersonalityTest {

    private static final PlotId PLOT = new PlotId("creative", new PlotCoordinates(0, 0));
    private static final Instant WHEN = Instant.parse("2026-09-22T12:00:00Z");

    private final FakePlotRepository plots = new FakePlotRepository();

    private final UUID owner = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();

    /**
     * A catalogue offering one disc to everybody, one to the owner alone, and one hour.
     *
     * <p>Anything else is not on offer, which is how both an id nobody wrote and an id the operator has
     * since taken off the list read from here. They are two sentences and one decision.
     */
    private final SetPersonality.OnOffer offered = (player, kind, id) -> switch (id) {
        case "cat", "midnight" -> true;
        case "pigstep" -> player.equals(owner);
        default -> false;
    };

    private final SetPersonality setting = new SetPersonality(plots, offered);

    private Plot claimed() {
        Plot plot = Plot.claimedBy(PLOT, owner, WHEN);
        plots.save(plot);
        return plot;
    }

    private Personality personality() {
        return plots.find(PLOT).orElseThrow().personality();
    }

    @Nested
    @DisplayName("choosing")
    final class Choosing {

        @Test
        @DisplayName("writes what was chosen")
        void writes() {
            claimed();

            assertThat(setting.set(owner, PLOT, Kind.MUSIC, "cat")).isInstanceOf(SetPersonality.Outcome.Changed.class);
            assertThat(personality().chosenMusic()).contains("cat");
        }

        @Test
        @DisplayName("writes nothing when it was already that")
        void already() {
            claimed();
            setting.set(owner, PLOT, Kind.MUSIC, "cat");

            assertThat(setting.set(owner, PLOT, Kind.MUSIC, "cat"))
                    .isInstanceOf(SetPersonality.Outcome.Unchanged.class);
        }

        @Test
        @DisplayName("leaves the other three alone")
        void oneAtATime() {
            claimed();
            setting.set(owner, PLOT, Kind.MUSIC, "cat");

            setting.set(owner, PLOT, Kind.TIME, "midnight");

            assertThat(personality().chosenMusic()).contains("cat");
            assertThat(personality().chosenTime()).contains("midnight");
            assertThat(personality().chosenAmbience()).isEmpty();
            assertThat(personality().chosenWeather()).isEmpty();
        }
    }

    @Nested
    @DisplayName("taking a choice off")
    final class Clearing {

        @Test
        @DisplayName("puts the plot back to following the world")
        void clears() {
            claimed();
            setting.set(owner, PLOT, Kind.MUSIC, "cat");

            setting.set(owner, PLOT, Kind.MUSIC, null);

            assertThat(personality().chosenMusic()).isEmpty();
            assertThat(personality().isPlain()).isTrue();
        }

        @Test
        @DisplayName("works for something the operator no longer offers")
        void clearsWhatIsGone() {
            Plot plot = claimed();
            // As if the operator had offered "vintage" last month and taken it off since. The row is still
            // on the plot, and an owner who could not take it off would be stuck with it for good.
            plots.save(plot.withPersonality(new Personality("vintage", null, null, null, null)));

            assertThat(setting.set(owner, PLOT, Kind.MUSIC, null)).isInstanceOf(SetPersonality.Outcome.Changed.class);
            assertThat(personality().chosenMusic()).isEmpty();
        }
    }

    @Nested
    @DisplayName("the refusals")
    final class Refusals {

        @Test
        @DisplayName("nothing the operator does not offer")
        void notOffered() {
            claimed();

            assertThat(setting.set(owner, PLOT, Kind.MUSIC, "nothing-like-this"))
                    .isEqualTo(new SetPersonality.Outcome.NotOnOffer(Kind.MUSIC, "nothing-like-this"));
            assertThat(personality().isPlain()).isTrue();
        }

        @Test
        @DisplayName("nothing the player has not unlocked")
        void notUnlocked() {
            Plot plot = claimed();
            plots.save(plot.withMember(stranger, Set.of(TrustGrade.SETTINGS)));

            assertThat(setting.set(stranger, PLOT, Kind.MUSIC, "pigstep"))
                    .isInstanceOf(SetPersonality.Outcome.NotOnOffer.class);
        }

        @Test
        @DisplayName("nobody who may not change the plot's settings")
        void notTheirs() {
            claimed();

            assertThat(setting.set(stranger, PLOT, Kind.MUSIC, "cat"))
                    .isInstanceOf(SetPersonality.Outcome.NotAllowed.class);
            assertThat(personality().isPlain()).isTrue();
        }

        @Test
        @DisplayName("a plot nobody owns")
        void unclaimed() {
            assertThat(setting.set(owner, PLOT, Kind.MUSIC, "cat"))
                    .isEqualTo(new SetPersonality.Outcome.NotClaimed(PLOT));
        }
    }

    @Test
    @DisplayName("a trusted member with settings may choose")
    void atrustedMember() {
        Plot plot = claimed();
        plots.save(plot.withMember(stranger, Set.of(TrustGrade.SETTINGS)));

        assertThat(setting.set(stranger, PLOT, Kind.MUSIC, "cat")).isInstanceOf(SetPersonality.Outcome.Changed.class);
    }
}
