package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.uxplima.plots.domain.PlotFlag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every flag has a name in every shipped language file.
 *
 * <p>A new flag does not compile without a key for its name, and the key carries the English one. A language file
 * that leaves it out still reads, in English, in the middle of a Turkish window. This reads every shipped language
 * file and asks for every flag, so the Turkish name is written the day the flag is.
 */
final class EveryFlagIsNamedInEveryLanguageTest {

    private static final Path MESSAGES = Path.of("src", "main", "resources", "messages");

    @Test
    @DisplayName("every flag has a name in every shipped language file")
    void everyFlagIsNamed() throws IOException {
        List<String> missing = new ArrayList<>();
        List<Path> files;
        try (Stream<Path> listed = Files.list(MESSAGES)) {
            files = listed.filter(path -> path.toString().endsWith(".conf"))
                    .sorted()
                    .toList();
        }
        assertThat(files).describedAs("the shipped language files").isNotEmpty();
        for (Path file : files) {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            for (PlotFlag flag : PlotFlag.values()) {
                String name = root.node("plot", "flag-name", flag.key()).getString("");
                if (name.isBlank()) {
                    missing.add(file.getFileName() + " -> plot.flag-name." + flag.key());
                }
            }
        }

        assertThat(missing).describedAs("name the flag in every language file").isEmpty();
    }
}
