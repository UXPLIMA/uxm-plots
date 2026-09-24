package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A date sent to Discord is Discord's own timestamp, which every reader sees in their own time.
 *
 * <p>The contest announcements said {@code Building closes 2026-09-24T10:20:00Z}: UTC, in a format no player reads.
 */
final class DiscordDatesTest {

    private static final Path WATCH =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "ContestWatch.java");

    @Test
    @DisplayName("a moment is written as a Discord timestamp")
    void aMomentIsATimestamp() {
        assertThat(Announcements.when(Instant.parse("2026-09-24T10:20:00Z"))).isEqualTo("<t:1790245200:f>");
    }

    @Test
    @DisplayName("no date the watch announces is written as the instant's own text")
    void noDateIsRaw() throws IOException {
        String watch = Files.readString(WATCH, StandardCharsets.UTF_8).replaceAll("\\s+", "");

        assertThat(watch).doesNotContainPattern("From\\(\\)\\.toString\\(\\)");
        assertThat(watch).contains("Announcements.when(contest.schedule()");
    }
}
