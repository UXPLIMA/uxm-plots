package com.uxplima.plots.adapter.outbound.contest;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A contest that names no announcement starts when it is first read, and keeps that start. */
class ContestFilesTest {

    private static final Instant FIRST_READ = Instant.parse("2026-12-07T10:08:30Z");

    @TempDir
    Path folder;

    private final List<String> problems = new ArrayList<>();

    private ContestFiles readAt(Instant now) {
        return new ContestFiles(folder, Clock.fixed(now, ZoneOffset.UTC), problems::add);
    }

    @Test
    void aContestWithNoAnnouncementStartsWhenFirstReadAndKeepsThatStart() throws IOException {
        Path file = folder.resolve("spring.conf");
        Files.writeString(file, """
                # Mine, between two blocks.
                name = "Spring"

                schedule {
                  # announced-at = "2026-10-01 18:00"
                  building-hours = 72
                }
                """);

        ContestFiles first = readAt(FIRST_READ);
        ContestFiles later = readAt(FIRST_READ.plusSeconds(3 * 3600));

        Instant announced = Instant.parse("2026-12-07T10:08:00Z");
        assertThat(first.find("spring").orElseThrow().schedule().announcedAt()).isEqualTo(announced);
        assertThat(later.find("spring").orElseThrow().schedule().announcedAt()).isEqualTo(announced);
        assertThat(later.find("spring").orElseThrow().schedule().building()).hasHours(72);
        assertThat(Files.readString(file))
                .contains("# Mine, between two blocks.", "# announced-at = \"2026-10-01 18:00\"")
                .containsOnlyOnce("schedule.announced-at = \"2026-12-07 10:08\"");
        assertThat(problems).isEmpty();
    }

    @Test
    void aWrittenAnnouncementIsReadAsWrittenAndTheFileIsLeftAlone() throws IOException {
        Path file = folder.resolve("autumn.conf");
        String written = """
                schedule {
                  announced-at = "2026-10-01 18:00"
                }
                """;
        Files.writeString(file, written);

        ContestFiles files = readAt(FIRST_READ);

        assertThat(files.find("autumn").orElseThrow().schedule().announcedAt())
                .isEqualTo(Instant.parse("2026-10-01T18:00:00Z"));
        assertThat(Files.readString(file)).isEqualTo(written);
    }
}
