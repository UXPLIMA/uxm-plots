package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The word at the front of a line is one word per language, and it is that language's word.
 *
 * <p>UI-STYLE says the label of a prefix is a word a translator moves. The Turkish file moved it twelve times out of
 * two hundred and eleven: the other lines said "ERROR" to a Turkish reader, and four lines still wore "Şablon", the
 * template plugin's own label, which this plugin was copied from. A bot set to Turkish read "ERROR ▶" first.
 */
final class EveryLanguageWritesItsOwnLabelsTest {

    private static final Path FOLDER = Path.of("src", "main", "resources", "messages");
    private static final String ENGLISH = "messages_en.conf";

    private static final Pattern TAG = Pattern.compile("<tag:'([^']*)'>");
    private static final Pattern ERROR_TAG = Pattern.compile("<etag:'([^']*)'>");
    private static final Pattern TIGHT = Pattern.compile("<e?tag:'[^']*'><");

    @Test
    @DisplayName("each language file writes one line label and one error label, all the way through")
    void oneLabelEach() throws IOException {
        for (Path file : files()) {
            String text = Files.readString(file, StandardCharsets.UTF_8);

            assertThat(labels(text, TAG))
                    .describedAs("%s writes more than one label at the front of its lines", file.getFileName())
                    .hasSize(1);
            assertThat(labels(text, ERROR_TAG))
                    .describedAs("%s writes more than one label at the front of its errors", file.getFileName())
                    .hasSize(1);
        }
    }

    @Test
    @DisplayName("no other language borrows the English word for an error")
    void noBorrowedErrorWord() throws IOException {
        Set<String> english = labels(Files.readString(FOLDER.resolve(ENGLISH), StandardCharsets.UTF_8), ERROR_TAG);
        for (Path file : files()) {
            if (file.getFileName().toString().equals(ENGLISH)) {
                continue;
            }
            assertThat(labels(Files.readString(file, StandardCharsets.UTF_8), ERROR_TAG))
                    .describedAs("%s tells its reader about an error in English", file.getFileName())
                    .doesNotContainAnyElementsOf(english);
        }
    }

    @Test
    @DisplayName("a line label is followed by a space in every shipped file, effect lines included")
    void aLabelIsFollowedByASpace() throws IOException {
        List<String> tight = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src", "main", "resources"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".conf"))
                    .sorted()
                    .toList()) {
                Matcher matcher = TIGHT.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    tight.add(file.getFileName() + ": " + matcher.group());
                }
            }
        }

        assertThat(tight)
                .describedAs("the vote thanks read \"PLOTS \u25b6Thank you\", with no space after the arrow")
                .isEmpty();
        assertThat(TIGHT.matcher("<tag:'PLOTS'><body>Thank").find()).isTrue();
    }

    @Test
    @DisplayName("the scan sees a second label and a borrowed one")
    void theScanCanSeeOne() {
        String mixed = "a = \"<etag:'HATA'> x\"\nb = \"<etag:'ERROR'> y\"\nc = \"<tag:'Şablon'> z\"";

        assertThat(labels(mixed, ERROR_TAG)).containsExactly("ERROR", "HATA");
        assertThat(labels(mixed, TAG)).containsExactly("Şablon");
    }

    private static List<Path> files() throws IOException {
        try (Stream<Path> files = Files.list(FOLDER)) {
            List<Path> found = files.filter(
                            path -> path.getFileName().toString().endsWith(".conf"))
                    .sorted()
                    .toList();
            assertThat(found).hasSizeGreaterThanOrEqualTo(2);
            return found;
        }
    }

    private static Set<String> labels(String text, Pattern pattern) {
        Set<String> found = new TreeSet<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }
}
