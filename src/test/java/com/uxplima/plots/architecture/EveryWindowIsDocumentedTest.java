package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every window the plugin ships is named in the plugin's own document, with what opens it.
 *
 * <p>Seven windows arrived in ten slices and the document named none of them. An operator reading it learnt
 * of a gallery and a shop and nothing of the members window, the flags, the sessions or the bench, which is
 * the part of the plugin a server's staff use every day.
 */
final class EveryWindowIsDocumentedTest {

    private static final Path MENUS = Path.of("src", "main", "resources", "menus");
    private static final Path DOCUMENT = Path.of("docs", "08-plots.md");

    @Test
    @DisplayName("every window file under menus/ is named in docs/08-plots.md")
    void everyWindowIsNamed() throws IOException {
        String document = Files.readString(DOCUMENT, StandardCharsets.UTF_8);
        List<String> windows;
        try (Stream<Path> files = Files.list(MENUS)) {
            windows = files.map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".conf"))
                    .sorted()
                    .toList();
        }

        assertThat(windows)
                .describedAs("no window was found, which is a folder that moved")
                .isNotEmpty();
        assertThat(windows)
                .describedAs("a window the document does not name is one an operator finds by accident")
                .allMatch(window -> document.contains("`" + window + "`"));
    }
}
