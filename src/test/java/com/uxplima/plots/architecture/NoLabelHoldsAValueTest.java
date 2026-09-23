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
 * Fails when a heading or a line label holds a value to be filled in.
 *
 * <p>A label is written in small capitals for a language that uses them, and that happens before any value is
 * filled in. {@code <h:'<contest>'>} became {@code <ᴄᴏɴᴛᴇꜱᴛ>}, which is no longer a tag, so the contest's info page
 * was headed with the word in angle brackets in English, and the board window the same. Turkish is not written in
 * small capitals, which is why only English showed it.
 */
final class NoLabelHoldsAValueTest {

    private static final Pattern LABEL_WITH_A_VALUE = Pattern.compile("<(?:h|tag|etag|g):'[^']*<[a-z_]+>[^']*'>");

    @Test
    @DisplayName("no heading or line label, in any language file or key default, holds a value")
    void noLabelHoldsAValue() throws IOException {
        List<Path> files = new ArrayList<>();
        try (Stream<Path> messages = Files.list(Path.of("src", "main", "resources", "messages"))) {
            messages.filter(path -> path.toString().endsWith(".conf")).forEach(files::add);
        }
        try (Stream<Path> menus = Files.list(Path.of("src", "main", "resources", "menus"))) {
            menus.forEach(files::add);
        }
        files.add(Path.of("src", "main", "java", "com", "uxplima", "plots", "application", "message", "Keys.java"));

        List<String> found = new ArrayList<>();
        for (Path file : files) {
            Matcher matcher = LABEL_WITH_A_VALUE.matcher(Files.readString(file, StandardCharsets.UTF_8));
            while (matcher.find()) {
                found.add(file.getFileName() + ": " + matcher.group());
            }
        }

        assertThat(found)
                .describedAs("write the value after the label, as <accent><contest>, not inside it")
                .isEmpty();
        assertThat(LABEL_WITH_A_VALUE.matcher("name = \"<h:'<contest>'>\"").find())
                .isTrue();
        assertThat(LABEL_WITH_A_VALUE.matcher("header = \"<h:'Contests'>\"").find())
                .isFalse();
    }
}
