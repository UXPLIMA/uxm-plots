package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** A moment reads the way its reader writes one, and never the way an instant prints itself. */
final class ReadableDatesTest {

    private static final Instant WHEN = Instant.parse("2026-09-23T07:34:21.889336079Z");
    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    @Test
    @DisplayName("the day is in the reader's language and the server's zone")
    void theDayIsTheReaders() {
        assertThat(ReadableDates.day(WHEN, Locale.ENGLISH, ISTANBUL)).contains("Sep", "23", "2026");
        assertThat(ReadableDates.day(WHEN, Locale.forLanguageTag("tr"), ISTANBUL))
                .contains("Eyl", "23", "2026");
    }

    @Test
    @DisplayName("the moment carries the hour in the server's zone, and nothing an instant prints")
    void theMomentHasTheHour() {
        String moment = ReadableDates.moment(WHEN, Locale.forLanguageTag("tr"), ISTANBUL);

        assertThat(moment).contains("10:34").doesNotContain("T07", "Z");
    }
}
