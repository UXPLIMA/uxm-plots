package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.domain.PlotId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.helpers.NOPLogger;

/**
 * A rate is a number over a length of time, so the clock is handed in and the test moves it rather than
 * sleeping. A test that had to wait a second for each case would be a test nobody runs.
 */
final class RedstoneLimiterTest {

    private static final PlotId PLOT = PlotId.of("creative", 0, 0);
    private static final PlotId OTHER = PlotId.of("creative", 1, 0);

    private final MovableClock clock = new MovableClock(Instant.parse("2026-09-21T12:00:00Z"));
    private PluginSettings.Redstone rules = new PluginSettings.Redstone(true, 3, Duration.ofSeconds(30L), List.of());
    private final RedstoneLimiter limiter = new RedstoneLimiter(() -> rules, NOPLogger.NOP_LOGGER, clock);

    /** Every plot this limiter has said out loud that it switched off. */
    private final java.util.List<PlotId> told = new java.util.ArrayList<>();

    private RedstoneLimiter tellingLimiter() {
        return new RedstoneLimiter(() -> rules, told::add, NOPLogger.NOP_LOGGER, clock);
    }

    @Test
    @DisplayName("the notice fires once when a plot is switched off, not once per blocked event")
    void thenoticeFiresOncePerPause() {
        RedstoneLimiter limiter = tellingLimiter();

        for (int at = 0; at < 200; at++) {
            limiter.allow(PLOT);
        }

        assertThat(told)
                .describedAs("a lag machine is by definition firing hundreds of events a second, so a"
                        + " notice per event would be this plugin spamming every staff member's chat"
                        + " harder than the machine is spamming the server")
                .containsExactly(PLOT);
    }

    @Test
    @DisplayName("a plot switched off twice is said twice, because it happened twice")
    void asecondPauseIsSaidAgain() {
        RedstoneLimiter limiter = tellingLimiter();
        for (int at = 0; at < 10; at++) {
            limiter.allow(PLOT);
        }
        clock.advance(Duration.ofSeconds(31L));
        for (int at = 0; at < 10; at++) {
            limiter.allow(PLOT);
        }

        assertThat(told)
                .describedAs("a machine rebuilt after the pause ran out is a new thing happening, and"
                        + " staff who were told the first time should be told the second")
                .containsExactly(PLOT, PLOT);
    }

    @Test
    @DisplayName("a plot under the limit is never said at all")
    void aquietPlotIsNeverSaid() {
        RedstoneLimiter limiter = tellingLimiter();

        assertThat(limiter.allow(PLOT)).isTrue();
        assertThat(limiter.allow(OTHER)).isTrue();

        assertThat(told).isEmpty();
    }

    @Test
    @DisplayName("changes under the limit are allowed")
    void underTheLimitIsAllowed() {
        assertThat(limiter.allow(PLOT)).isTrue();
        assertThat(limiter.allow(PLOT)).isTrue();
        assertThat(limiter.allow(PLOT)).isTrue();
    }

    @Test
    @DisplayName("the change that goes over is the one that is refused")
    void overTheLimitIsRefused() {
        limiter.allow(PLOT);
        limiter.allow(PLOT);
        limiter.allow(PLOT);

        assertThat(limiter.allow(PLOT)).isFalse();
        assertThat(limiter.isPaused(PLOT)).isTrue();
    }

    @Test
    @DisplayName("the pause holds for as long as it was given, and then lets go")
    void thepauseHoldsAndThenLetsGo() {
        for (int change = 0; change < 4; change++) {
            limiter.allow(PLOT);
        }
        assertThat(limiter.allow(PLOT)).isFalse();

        clock.advance(Duration.ofSeconds(29L));
        assertThat(limiter.allow(PLOT)).isFalse();

        clock.advance(Duration.ofSeconds(2L));
        assertThat(limiter.allow(PLOT)).isTrue();
        assertThat(limiter.isPaused(PLOT)).isFalse();
    }

    @Test
    @DisplayName("the count starts again with each second, so a busy burst is not punished twice")
    void thecountStartsAgainEachSecond() {
        limiter.allow(PLOT);
        limiter.allow(PLOT);
        limiter.allow(PLOT);

        clock.advance(Duration.ofSeconds(2L));

        assertThat(limiter.allow(PLOT)).isTrue();
        assertThat(limiter.allow(PLOT)).isTrue();
        assertThat(limiter.allow(PLOT)).isTrue();
        assertThat(limiter.allow(PLOT)).isFalse();
    }

    @Test
    @DisplayName("one plot going over does not stop another")
    void oneplotDoesNotStopAnother() {
        for (int change = 0; change < 5; change++) {
            limiter.allow(PLOT);
        }

        assertThat(limiter.allow(PLOT)).isFalse();
        assertThat(limiter.allow(OTHER)).isTrue();
    }

    @Test
    @DisplayName("an operator can let a plot go again once they have fixed what was running")
    void areleaseLetsItGo() {
        for (int change = 0; change < 5; change++) {
            limiter.allow(PLOT);
        }
        assertThat(limiter.isPaused(PLOT)).isTrue();

        limiter.release(PLOT);

        assertThat(limiter.isPaused(PLOT)).isFalse();
        assertThat(limiter.allow(PLOT)).isTrue();
    }

    @Test
    @DisplayName("letting a plot go says whether it was switched off, so staff are told the truth")
    void areleaseSaysWhetherItWasOff() {
        limiter.allow(OTHER);
        for (int change = 0; change < 5; change++) {
            limiter.allow(PLOT);
        }

        assertThat(limiter.release(PLOT))
                .describedAs("paused, and switched back on")
                .isTrue();
        assertThat(limiter.release(PLOT))
                .describedAs("already running, and nothing to switch on")
                .isFalse();
        assertThat(limiter.release(OTHER))
                .describedAs("counted but never over, which is running and not switched off")
                .isFalse();
    }

    @Test
    @DisplayName("turning it off allows everything and counts nothing")
    void turningItOffAllowsEverything() {
        rules = new PluginSettings.Redstone(false, 1, Duration.ofSeconds(30L), List.of());

        for (int change = 0; change < 50; change++) {
            assertThat(limiter.allow(PLOT)).isTrue();
        }
        assertThat(limiter.watching()).isZero();
    }

    @Test
    @DisplayName("a plot that has gone quiet is forgotten, so the map never outgrows the server")
    void aquietPlotIsForgotten() {
        limiter.allow(PLOT);
        assertThat(limiter.watching()).isEqualTo(1);

        clock.advance(Duration.ofMinutes(2L));
        limiter.forgetIdle();

        assertThat(limiter.watching()).isZero();
    }

    @Test
    @DisplayName("a plot that is still paused is not forgotten, or the pause would end early")
    void apausedPlotIsKept() {
        for (int change = 0; change < 5; change++) {
            limiter.allow(PLOT);
        }

        clock.advance(Duration.ofSeconds(20L));
        limiter.forgetIdle();

        assertThat(limiter.watching()).isEqualTo(1);
        assertThat(limiter.isPaused(PLOT)).isTrue();
    }

    /** A clock a test moves by hand. */
    private static final class MovableClock extends Clock {

        private Instant now;

        MovableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
