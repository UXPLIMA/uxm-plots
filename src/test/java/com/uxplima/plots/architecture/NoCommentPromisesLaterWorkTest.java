package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * No comment in the code says a part of this plugin comes later.
 *
 * <p>There is no staged release: version one carries everything. {@code ContestCommand} said it was read only
 * for now and that entering, voting and the result would come later, and every one of them had come; the
 * sentence stayed and told a reader the contest half was unfinished. A promise of later work in a comment is
 * either a feature that is missing or a sentence that is wrong, and either one is a defect to fix rather than
 * a note to leave.
 */
final class NoCommentPromisesLaterWorkTest {

    private static final Path MAIN = Path.of("src", "main", "java");

    /** A comment, block or line. */
    private static final Pattern COMMENT = Pattern.compile("(?s)/\\*.*?\\*/|//[^\\n]*");

    /** The ways a comment says the rest is coming. */
    private static final List<String> LATER =
            List.of("for now", "come with the", "comes with the", "next slice", "a later slice", "todo", "fixme");

    @Test
    @DisplayName("no comment says part of the plugin is still to come")
    void nothingIsPromisedLater() throws IOException {
        List<String> promised = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher comment = COMMENT.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (comment.find()) {
                    String text = comment.group()
                            .replaceAll("\\s*\\*\\s*", " ")
                            .replaceAll("\\s+", " ")
                            .toLowerCase(Locale.ROOT);
                    for (String later : LATER) {
                        if (text.contains(later)) {
                            promised.add(file.getFileName() + ": \"" + later + "\"");
                        }
                    }
                }
            }
        }

        assertThat(promised)
                .describedAs("version one carries everything: build what the comment promises, or fix the sentence")
                .isEmpty();
    }
}
