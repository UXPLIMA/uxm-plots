package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Nothing in the domain or the application reads the wall clock for itself.
 *
 * <p>Every rule in this plugin that depends on time takes a {@link java.time.Clock}: the rating cooldown,
 * the visit sweep, the guestbook, the building session, the trending score, the contest phases. That is not
 * a style: it is the single reason any of them can be proved, and the reason a contest needs no catching up
 * after a restart.
 *
 * <p>A phase worked out from an injected clock is a phase that is right the moment anybody asks, whatever
 * the server was doing before. The alternative, which every competitor ships, is a stored state and a
 * catch-up routine that only ever runs on the morning it is needed and has therefore never been tested.
 *
 * <p>One {@code Instant.now()} undoes it quietly. The code works, the feature looks right on a running
 * server, and the test that would have caught the edge cannot be written any more, because there is no way
 * to put the clock anywhere.
 *
 * <p>The adapters are allowed it. Somebody has to read the real clock, and an adapter is where the real
 * anything is read: the composition root hands {@code Clock.systemUTC()} down and everything below takes
 * it as an argument.
 */
final class NoRuleReadsTheWallClockTest {

    private static final List<Path> PURE = List.of(
            Path.of("src", "main", "java", "com", "uxplima", "plots", "domain"),
            Path.of("src", "main", "java", "com", "uxplima", "plots", "application"));

    /** Every way of asking the machine what time it is without being handed a clock. */
    private static final Pattern WALL_CLOCK =
            Pattern.compile("\\b(Instant\\.now\\(\\)|System\\.currentTimeMillis\\(\\)|System\\.nanoTime\\(\\)"
                    + "|LocalDate\\.now\\(\\)|LocalDateTime\\.now\\(\\)|ZonedDateTime\\.now\\(\\)"
                    + "|Clock\\.systemUTC\\(\\)|Clock\\.systemDefaultZone\\(\\))");

    @Test
    @DisplayName("no rule in the domain or the application reads the wall clock")
    void noruleReadsTheWallClock() throws IOException {
        List<String> reading = new ArrayList<>();

        for (Path root : PURE) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file :
                        files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    Matcher found = WALL_CLOCK.matcher(Files.readString(file, StandardCharsets.UTF_8));
                    while (found.find()) {
                        reading.add(file.getFileName() + " reads " + found.group(1));
                    }
                }
            }
        }

        assertThat(reading)
                .describedAs("A rule that reads the wall clock is a rule nobody can put a clock under, so its"
                        + " edges cannot be tested and a contest phase or a cooldown has to be caught up by"
                        + " hand after a restart. Take a Clock as an argument: the composition root has one.")
                .isEmpty();
    }

    @Test
    @DisplayName("the pure layers really do take clocks, so a clean pass is not an empty scan")
    void therulesTakeClocks() throws IOException {
        List<String> taking = new ArrayList<>();

        for (Path root : PURE) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file :
                        files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    if (Files.readString(file, StandardCharsets.UTF_8).contains("Clock clock")) {
                        taking.add(file.getFileName().toString());
                    }
                }
            }
        }

        assertThat(taking)
                .describedAs("this plugin has rules that depend on time, so a scan finding none that takes a"
                        + " clock is a broken scan rather than a plugin with no such rules")
                .isNotEmpty();
    }
}
