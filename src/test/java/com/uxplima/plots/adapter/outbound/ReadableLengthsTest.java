package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

/** Time left reads the way a wall clock counts it: rounded up, with a smaller unit of nothing left out. */
class ReadableLengthsTest {

    @Test
    void aLengthJustStartedReadsAsTheWholeLength() {
        assertThat(ReadableLengths.parts(Duration.ofDays(3).minusMillis(300))).containsExactly(3, 0, 0, 0);
        assertThat(ReadableLengths.parts(Duration.ofDays(2).minusSeconds(1))).containsExactly(2, 0, 0, 0);
    }

    @Test
    void theSmallerUnitIsRoundedUp() {
        assertThat(ReadableLengths.parts(Duration.ofHours(26).plusMinutes(10))).containsExactly(1, 3, 0, 0);
        assertThat(ReadableLengths.parts(Duration.ofMinutes(90).plusSeconds(1))).containsExactly(0, 1, 31, 0);
        assertThat(ReadableLengths.parts(Duration.ofSeconds(59).plusMillis(1))).containsExactly(0, 0, 1, 0);
    }

    @Test
    void justUnderADayReadsAsADay() {
        assertThat(ReadableLengths.parts(Duration.ofDays(1).minusSeconds(30))).containsExactly(1, 0, 0, 0);
    }

    @Test
    void nothingLeftReadsAsNoSeconds() {
        assertThat(ReadableLengths.parts(Duration.ofSeconds(-5))).containsExactly(0, 0, 0, 0);
        assertThat(ReadableLengths.parts(Duration.ZERO)).containsExactly(0, 0, 0, 0);
    }
}
