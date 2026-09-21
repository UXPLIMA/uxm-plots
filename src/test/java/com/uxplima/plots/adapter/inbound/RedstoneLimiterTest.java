package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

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
    private PluginSettings.Redstone rules = new PluginSettings.Redstone(true, 3, Duration.ofSeconds(30L));
    private final RedstoneLimiter limiter = new RedstoneLimiter(() -> rules, NOPLogger.NOP_LOGGER, clock);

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
    @DisplayName("turning it off allows everything and counts nothing")
    void turningItOffAllowsEverything() {
        rules = new PluginSettings.Redstone(false, 1, Duration.ofSeconds(30L));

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
