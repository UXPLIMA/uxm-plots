package com.uxplima.plots.domain.personality;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * What a plot feels like to stand in, and the one part of it that is not felt at all.
 *
 * <p>Requirement thirty five: time and weather are per plot, sent to the players inside it, and the
 * server's own time and weather never change. That is the whole shape of this record and it is why every
 * one of these is a name rather than a value: the plugin ships no hour and no sky, it ships the sending.
 *
 * <p>Four of the five choices are sent to whoever is standing in the plot. The fifth, the hologram theme,
 * changes the sign everybody outside it reads and is sent to nobody, which is why "has this plot chosen
 * anything" and "is there anything to send somebody" stopped being the same question the day it arrived.
 * A plot whose owner had picked only a theme would have had every visitor counted as being sent
 * something, and sent nothing: the count in the doctor is the only place that showed.
 */
final class PersonalityTest {

    @Nested
    @DisplayName("what a plot has chosen")
    final class Chosen {

        @Test
        @DisplayName("is nothing at all on a plot that sounds like the world around it")
        void plainIsPlain() {
            assertThat(Personality.PLAIN.isPlain()).isTrue();
            assertThat(Personality.PLAIN.sendsAnything()).isFalse();
            assertThat(Personality.PLAIN.chosenTime()).isEmpty();
            assertThat(Personality.PLAIN.chosenWeather()).isEmpty();
        }

        @Test
        @DisplayName("is one thing different, and the other four left exactly as they were")
        void withChangesOneThing() {
            Personality full = Personality.PLAIN
                    .with(Kind.MUSIC, "vintage")
                    .with(Kind.AMBIENCE, "embers")
                    .with(Kind.TIME, "noon")
                    .with(Kind.WEATHER, "clear")
                    .with(Kind.HOLOGRAM, "far");

            Personality changed = full.with(Kind.TIME, "midnight");

            assertThat(changed.chosenTime()).contains("midnight");
            assertThat(changed.chosenMusic()).contains("vintage");
            assertThat(changed.chosenAmbience()).contains("embers");
            assertThat(changed.chosenWeather()).contains("clear");
            assertThat(changed.chosenHologram()).contains("far");
        }

        @Test
        @DisplayName("is taken off by choosing nothing, which is how an owner goes back to the world")
        void anullTakesItOff() {
            Personality chosen = Personality.PLAIN.with(Kind.TIME, "noon");

            assertThat(chosen.with(Kind.TIME, null).chosenTime()).isEmpty();
            assertThat(chosen.with(Kind.TIME, "   ").chosenTime())
                    .describedAs("a blank is a name nobody wrote, not a name made of spaces")
                    .isEmpty();
        }

        @Test
        @DisplayName("answers for the kind it is asked about and no other")
        void ofAnswersTheKind() {
            Personality chosen = Personality.PLAIN.with(Kind.WEATHER, "storm");

            for (Kind kind : Kind.values()) {
                assertThat(chosen.of(kind))
                        .describedAs("%s", kind)
                        .isEqualTo(kind == Kind.WEATHER ? chosen.chosenWeather() : java.util.Optional.empty());
            }
        }
    }

    @Nested
    @DisplayName("what is sent to somebody standing there")
    final class Sending {

        @Test
        @DisplayName("is each of the four a player is shown")
        void thefourAreSent() {
            for (Kind kind : Kind.values()) {
                if (kind == Kind.HOLOGRAM) {
                    continue;
                }
                assertThat(Personality.PLAIN.with(kind, "something").sendsAnything())
                        .describedAs("%s is shown to whoever is standing in the plot", kind)
                        .isTrue();
            }
        }

        @Test
        @DisplayName("is nothing on a plot whose owner picked only a hologram theme")
        void athemeIsSentToNobody() {
            Personality themed = Personality.PLAIN.with(Kind.HOLOGRAM, "far");

            // The sign is read by everybody outside the plot and sent to nobody inside it. Counting a
            // visitor as being sent something because of it makes the doctor's line untrue, and that line
            // is the only place anybody would ever see it.
            assertThat(themed.isPlain())
                    .describedAs("the plot has chosen something and it has to be stored")
                    .isFalse();
            assertThat(themed.sendsAnything())
                    .describedAs("and there is nothing to send anybody standing in it")
                    .isFalse();
        }

        @Test
        @DisplayName("is still there when a theme is picked beside the four")
        void athemeDoesNotHideTheRest() {
            Personality both = Personality.PLAIN.with(Kind.TIME, "noon").with(Kind.HOLOGRAM, "far");

            assertThat(both.sendsAnything()).isTrue();
            assertThat(both.chosenHologram()).contains("far");
        }
    }
}
