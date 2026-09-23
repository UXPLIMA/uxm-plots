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
 * Fails when a word is written into a placeholder as a literal.
 *
 * <p>{@link NoInlineTextTest} catches a sentence, because a sentence carries a MiniMessage tag. A word carries
 * none, so it slipped through: "no limit" went into the slot line, "delete" and "phase" into the staff bench, all
 * in English inside sentences every other language writes for itself. A word a player reads is a key, and a verb
 * a sentence depends on is a sentence of its own.
 *
 * <p>Only a placeholder whose whole value is one literal is caught. A number format such as {@code "%.2f"} handed
 * to {@code String.format} is not the value itself and is left alone.
 */
final class NoWordIsSpeltIntoAPlaceholderTest {

    private static final Path SOURCE_ROOT = Path.of("src", "main", "java");

    /** A placeholder whose value is one literal with a letter in it, across as many lines as the formatter used. */
    private static final Pattern WORD_VALUE =
            Pattern.compile("Text\\.placeholder\\(\\s*\"[^\"]*\"\\s*,\\s*(\"[^\"]*[A-Za-z][^\"]*\")\\s*\\)");

    @Test
    @DisplayName("no placeholder is handed a word written into the code")
    void noWordIsSpelt() throws IOException {
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(SOURCE_ROOT)) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                offenders.addAll(wordsIn(file));
            }
        }

        assertThat(offenders)
                .describedAs("Give the word a key in Keys, or give the sentence a key of its own.")
                .isEmpty();
    }

    @Test
    @DisplayName("the scan sees a spelt word over two lines, and leaves a number format alone")
    void theScanCanSeeOne() throws IOException {
        Path sample = Files.createTempFile("spelt", ".java");
        try {
            Files.writeString(sample, """
                    send(staff, Keys.DONE, Text.placeholder(
                            "verb", "delete"));
                    send(staff, Keys.SCORE, Text.placeholder("score", String.format("%.2f", score)));
                    """);
            assertThat(wordsIn(sample)).singleElement().asString().contains("\"delete\"");
        } finally {
            Files.delete(sample);
        }
    }

    private static List<String> wordsIn(Path file) throws IOException {
        String source = Files.readString(file, StandardCharsets.UTF_8);
        List<String> found = new ArrayList<>();
        Matcher matcher = WORD_VALUE.matcher(source);
        while (matcher.find()) {
            int line = 1
                    + (int) source.substring(0, matcher.start())
                            .chars()
                            .filter(c -> c == '\n')
                            .count();
            found.add(file.getFileName() + ":" + line + " -> " + matcher.group(1));
        }
        return found;
    }
}
