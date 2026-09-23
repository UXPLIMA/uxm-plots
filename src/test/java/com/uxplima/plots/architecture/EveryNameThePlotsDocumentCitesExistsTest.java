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
 * Every class the plots document names is a class the plugin has.
 *
 * <p>The document tells an operator, and the next person to change the code, which class holds which rule:
 * {@code BuildShape} for the edge of a merged build, {@code PlotGrid} for the strip a merge opens. A name that
 * was renamed breaks nothing that compiles, and a reader who follows two dead names stops following them.
 *
 * <p>Only this document. The others name the APIs this plugin forbids and the example classes of a template on
 * purpose, and a type from the library the plugin imports counts as one it has.
 */
final class EveryNameThePlotsDocumentCitesExistsTest {

    private static final Path DOCUMENT = Path.of("docs", "08-plots.md");

    /** A class name in backticks: two capitals at least, so a word like {@code Scheduler} is left alone. */
    private static final Pattern NAME = Pattern.compile("`([A-Z][a-z][A-Za-z0-9]*[A-Z][A-Za-z0-9]*)`");

    private static final Pattern IMPORT = Pattern.compile("(?m)^import (?:static )?[\\w.]+\\.([A-Z]\\w*)(?:\\.\\w+)?;");

    @Test
    @DisplayName("every class the plots document names is in the plugin or imported by it")
    void everyCitedNameExists() throws IOException {
        Set<String> known = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src"))) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String name = file.getFileName().toString();
                known.add(name.substring(0, name.length() - ".java".length()));
                Matcher imported = IMPORT.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (imported.find()) {
                    known.add(imported.group(1));
                }
            }
        }
        List<String> cited = new ArrayList<>();
        Matcher named = NAME.matcher(Files.readString(DOCUMENT, StandardCharsets.UTF_8));
        while (named.find()) {
            cited.add(named.group(1));
        }

        assertThat(cited)
                .describedAs("the document was read, so a clean pass is not an empty one")
                .isNotEmpty();
        assertThat(cited.stream().filter(name -> !known.contains(name)).toList())
                .describedAs("a name the document points at and the code no longer has")
                .isEmpty();
    }
}
