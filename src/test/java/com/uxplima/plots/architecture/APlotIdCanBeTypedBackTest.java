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
 * Fails when a command reads a plot as one word.
 *
 * <p>This plugin writes a plot as {@code creative:-1;0} on every page, and a single word stops at the colon, so
 * {@code /plot tp creative:-1;0} was refused by the command itself, before the plugin read it. The javadoc of
 * that very command gave the id as its example. A plot argument is the rest of the line. So is visit's, which
 * took a player only and answered an id as a player nobody had seen.
 */
final class APlotIdCanBeTypedBackTest {

    /** An argument that may be a plot: {@code plot}, or {@code target}, which visit reads as a player or a plot. */
    private static final Pattern PLOT_ARGUMENT = Pattern.compile("@Arg\\(([^)]*\"(?:plot|target)\"[^)]*)\\)");

    @Test
    @DisplayName("every plot argument takes the rest of the line")
    void everyPlotArgumentIsGreedy() throws IOException {
        List<String> cut = new ArrayList<>();
        int seen = 0;
        try (Stream<Path> sources = Files.walk(Path.of("src", "main", "java"))) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher matcher = PLOT_ARGUMENT.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    seen++;
                    if (!matcher.group(1).contains("greedy = true")) {
                        cut.add(file.getFileName() + ": " + matcher.group());
                    }
                }
            }
        }

        assertThat(seen)
                .describedAs("tp and visit go to a plot and one decides a report about one, so fewer found is a"
                        + " scan that stopped reading")
                .isGreaterThanOrEqualTo(3);
        assertThat(cut)
                .describedAs("make it @Arg(value = \"plot\", greedy = true)")
                .isEmpty();
    }
}
