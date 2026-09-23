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
 * Fails when a date is formatted in the machine's language rather than the reader's.
 *
 * <p>A localized formatter given no locale takes the host's, so a Turkish reader on an English host read "Sep 23"
 * under every guestbook note, every report on the staff desk and every dormant plot on the inactive list. Three
 * windows did it the same way, which is the shape a guard is for: every localized formatter is handed a locale
 * before it formats.
 */
final class EveryDateIsInTheReadersLanguageTest {

    private static final Path SOURCE_ROOT = Path.of("src", "main", "java");

    /** A localized formatter, and everything up to the format call that uses it. */
    private static final Pattern LOCALIZED =
            Pattern.compile("DateTimeFormatter\\.ofLocalized\\w*\\([^;]*?\\.format\\(", Pattern.DOTALL);

    @Test
    @DisplayName("every localized date formatter is given the reader's locale before it formats")
    void everyFormatterIsGivenALocale() throws IOException {
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(SOURCE_ROOT)) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                offenders.addAll(unlocalized(file));
            }
        }

        assertThat(offenders)
                .describedAs("call withLocale with the reader's locale")
                .isEmpty();
    }

    @Test
    @DisplayName("the scan sees a formatter with no locale, and passes one that has it")
    void theScanCanSeeOne() throws IOException {
        Path sample = Files.createTempFile("dates", ".java");
        try {
            Files.writeString(sample, """
                    String a = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                            .withZone(zone)
                            .format(when);
                    String b = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                            .withLocale(reader)
                            .withZone(zone)
                            .format(when);
                    """);
            assertThat(unlocalized(sample)).hasSize(1);
        } finally {
            Files.delete(sample);
        }
    }

    /**
     * A moment printed as itself. An instant's own text is {@code 2026-09-23T07:34:21.889336079Z}, which the info
     * page, the picture list and a let plot's refusal all showed a player. None of them used a formatter, so the
     * test above had nothing to see. The accessors a moment is read through here all end in {@code At}, or are
     * one of the few words below.
     */
    private static final Pattern RAW_MOMENT =
            Pattern.compile("\\.(\\w*At|until|since|when|expires)\\(\\)\\.toString\\(\\)"
                    + "|String\\.valueOf\\(\\w+(?:\\.\\w+(?:\\(\\))?)*\\.(\\w*At|until|since|when|expires)\\(\\)\\)");

    @Test
    @DisplayName("no moment is printed as an instant prints itself")
    void noMomentIsPrintedRaw() throws IOException {
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(SOURCE_ROOT)) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                offenders.addAll(raw(
                        Files.readString(file, StandardCharsets.UTF_8),
                        file.getFileName().toString()));
            }
        }

        assertThat(offenders)
                .describedAs("format it with ReadableDates in the reader's language")
                .isEmpty();
    }

    @Test
    @DisplayName("the raw scan sees both ways of printing a moment, and passes a formatted one or a count")
    void theRawScanCanSeeOne() {
        String source = """
                Text.placeholder("when", plot.claimedAt().toString());
                Text.placeholder("until", String.valueOf(let.tenancy().until()));
                Text.placeholder("when", ReadableDates.day(plot.claimedAt(), reader, zone));
                Text.placeholder("hours", String.valueOf(hoursOf(showing.until())));
                """;

        assertThat(raw(source, "sample")).hasSize(2);
    }

    private static List<String> raw(String source, String name) {
        List<String> found = new ArrayList<>();
        Matcher matcher = RAW_MOMENT.matcher(source);
        while (matcher.find()) {
            found.add(name + ": " + matcher.group());
        }
        return found;
    }

    private static List<String> unlocalized(Path file) throws IOException {
        String source = Files.readString(file, StandardCharsets.UTF_8);
        List<String> found = new ArrayList<>();
        Matcher matcher = LOCALIZED.matcher(source);
        while (matcher.find()) {
            if (!matcher.group().contains(".withLocale(")) {
                int line = 1
                        + (int) source.substring(0, matcher.start())
                                .chars()
                                .filter(c -> c == '\n')
                                .count();
                found.add(file.getFileName() + ":" + line);
            }
        }
        return found;
    }
}
