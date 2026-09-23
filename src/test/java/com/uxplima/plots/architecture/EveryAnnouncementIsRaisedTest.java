package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.uxplima.plots.domain.notice.Announcement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every event an operator can send to Discord is one something in the plugin actually sends.
 *
 * <p>The file, the enum and the sender can all agree while nothing raises an event: a webhook an operator wires up,
 * tests, and never hears from. That shape happened here with the expiry warnings, written in full in both
 * languages and called by nobody. So each event is looked for where the plugin raises it, which is anywhere but
 * the enum that names it and the class that sends it.
 */
final class EveryAnnouncementIsRaisedTest {

    private static final Path SOURCE_ROOT = Path.of("src", "main", "java");

    /** The enum itself and the sender, which name every event without raising any. */
    private static final List<String> NOT_RAISERS = List.of("Announcement.java", "Announcements.java");

    @Test
    @DisplayName("every announcement is raised somewhere in the plugin")
    void everyAnnouncementIsRaised() throws IOException {
        String raisers = raisers();
        List<String> silent = new ArrayList<>();
        for (Announcement event : Announcement.values()) {
            if (!raisers.contains("Announcement." + event.name())) {
                silent.add(event.name());
            }
        }

        assertThat(raisers).describedAs("the scan read the plugin's source").isNotBlank();
        assertThat(silent)
                .describedAs("events an operator can wire up and never hear from")
                .isEmpty();
    }

    /** Every source file that could raise an event, read as one. */
    private static String raisers() throws IOException {
        StringBuilder all = new StringBuilder();
        try (Stream<Path> sources = Files.walk(SOURCE_ROOT)) {
            for (Path file : sources.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> !NOT_RAISERS.contains(path.getFileName().toString()))
                    .toList()) {
                all.append(Files.readString(file, StandardCharsets.UTF_8)).append('\n');
            }
        }
        return all.toString();
    }
}
