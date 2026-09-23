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
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every word a shipped catalogue offers is a key, and every language file has a line for it.
 *
 * <p>The catalogues shipped their words written out in English, "Storm", "Medieval", "Gold veined floor", so a
 * Turkish player chose the weather in Turkish and read that it was now Storm. A word an operator writes stands as
 * they wrote it, which is their choice; a word this plugin ships is read in every language it ships.
 */
final class EveryShippedCatalogueWordIsTranslatedTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    private static final Pattern WORD = Pattern.compile("\\bword\\s*=\\s*\"([^\"]*)\"");

    @Test
    @DisplayName("every shipped catalogue word is a key, and every language has its line")
    void everyWordIsAKeyWithALine() throws IOException {
        List<String> keys = new ArrayList<>();
        List<String> written = new ArrayList<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("catalogues"))) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".conf")).toList()) {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    if (line.strip().startsWith("#")) {
                        continue;
                    }
                    Matcher word = WORD.matcher(line);
                    while (word.find()) {
                        if (word.group(1).startsWith("@")) {
                            keys.add(word.group(1).substring(1));
                        } else {
                            written.add(file.getFileName() + ": " + word.group(1));
                        }
                    }
                }
            }
        }
        assertThat(keys)
                .describedAs("the catalogues offer words, so finding none is a broken walk")
                .hasSizeGreaterThan(30);
        assertThat(written)
                .describedAs("a shipped word written out is read in that one language by every player")
                .isEmpty();

        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("messages"))) {
            for (Path language :
                    files.filter(path -> path.toString().endsWith(".conf")).toList()) {
                ConfigurationNode root = HoconConfigurationLoader.builder()
                        .path(language)
                        .build()
                        .load();
                for (String key : keys) {
                    if (root.node((Object[]) key.split("\\.")).virtual()) {
                        missing.add(language.getFileName() + " " + key);
                    }
                }
            }
        }
        assertThat(missing)
                .describedAs("a key without its line reads as its path, which is the operator's clue and a"
                        + " player's nonsense")
                .isEmpty();
    }
}
