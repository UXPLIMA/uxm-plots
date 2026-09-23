package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Fails when a language file opens the same top level block twice.
 *
 * <p>HOCON merges the two and keeps the later value of every key they share, without a word. The English file
 * held two {@code contest} blocks, and ten lines were written in both: an edit to the first copy was undone by
 * the second on load, and the line a translator changed was not the line a player read.
 */
final class NoLanguageFileOpensABlockTwiceTest {

    private static final Path FOLDER = Path.of("src", "main", "resources", "messages");
    private static final Pattern TOP_LEVEL_BLOCK = Pattern.compile("(?m)^([\\w-]+)\\s*\\{\\s*$");

    @Test
    @DisplayName("each top level block is opened once in each language file")
    void eachBlockOnce() throws IOException {
        List<String> twice = new ArrayList<>();
        try (Stream<Path> files = Files.list(FOLDER)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".conf"))
                    .sorted()
                    .toList()) {
                for (String block : opened(Files.readString(file, StandardCharsets.UTF_8))) {
                    twice.add(file.getFileName() + ": " + block);
                }
            }
        }

        assertThat(twice).describedAs("merge the second copy into the first").isEmpty();
    }

    @Test
    @DisplayName("the scan sees a block opened twice, and not one nested under two parents")
    void theScanCanSeeOne() {
        assertThat(opened("contest {\n  a = 1\n}\nplot {\n  contest {\n  }\n}\ncontest {\n  b = 2\n}\n"))
                .containsExactly("contest");
    }

    /** Every top level block name that is opened more than once. */
    private static List<String> opened(String text) {
        Set<String> seen = new HashSet<>();
        List<String> twice = new ArrayList<>();
        Matcher matcher = TOP_LEVEL_BLOCK.matcher(text);
        while (matcher.find()) {
            if (!seen.add(matcher.group(1))) {
                twice.add(matcher.group(1));
            }
        }
        return twice;
    }
}
