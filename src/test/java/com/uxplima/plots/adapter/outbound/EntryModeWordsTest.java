package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/** Each entry mode reads in the reader's language, and no mode reaches a message as its id. */
final class EntryModeWordsTest {

    private static final Pattern RAW =
            Pattern.compile("Text\\.placeholder\\(\\s*\"mode\",\\s*[\\w.()]+\\.mode\\(\\)\\.id\\(\\)\\)");

    private PlayerMock reader;

    @BeforeEach
    void setUp() {
        reader = MockBukkit.mock().addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("both modes read in Turkish, and read apart")
    void everyModeHasAWord() throws IOException {
        Locale turkish = Locale.forLanguageTag("tr");
        Messages messages = new Messages(
                MessageCatalogLoader.fromNodes(
                        Map.of(
                                turkish,
                                HoconConfigurationLoader.builder()
                                        .path(Path.of("src", "main", "resources", "messages", "messages_tr.conf"))
                                        .build()
                                        .load()),
                        turkish),
                LocaleSource.ofDefault(turkish));
        List<String> words = new ArrayList<>();
        for (EntryMode mode : EntryMode.values()) {
            words.add(EntryModeWords.of(mode, messages, reader));
        }

        assertThat(words).doesNotHaveDuplicates().doesNotContain("own-plot", "fresh-plot");
        assertThat(EntryModeWords.of(EntryMode.OWN_PLOT, messages, reader)).isEqualTo("kendi plotu");
    }

    @Test
    @DisplayName("no mode reaches a message as its id")
    void noModeIsItsId() throws IOException {
        List<String> raw = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(Path.of("src", "main", "java"))) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (RAW.matcher(Files.readString(file, StandardCharsets.UTF_8)).find()) {
                    raw.add(file.getFileName().toString());
                }
            }
        }

        assertThat(raw).describedAs("write it with EntryModeWords").isEmpty();
        assertThat(RAW.matcher("Text.placeholder(\"mode\", contest.mode().id())")
                        .find())
                .isTrue();
    }
}
