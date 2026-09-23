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

import com.uxplima.plots.domain.personality.Kind;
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

/**
 * A catalogue word written as a key reads in the reader's language, and a feel reply names the kind in words.
 *
 * <p>Every catalogue promised that {@code word = "@some.key"} is read from the message catalogue, and nothing read
 * the mark: a disc written that way reached every player as its key. The reply to choosing a plot's weather said
 * "this plot's weather is storm" in Turkish too.
 */
final class EntryWordsTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private static final Path MAIN = Path.of("src", "main", "java");

    /** A catalogue word handed to a message as it stands, which is how the mark went unread. */
    private static final Pattern RAW =
            Pattern.compile("placeholder\\(\\s*\"[a-z_]+\",\\s*[\\w.()]*\\bword\\(\\)\\s*\\)");

    private PlayerMock reader;
    private Messages turkish;

    @BeforeEach
    void setUp() throws IOException {
        reader = MockBukkit.mock().addPlayer();
        turkish = new Messages(
                MessageCatalogLoader.fromNodes(
                        Map.of(
                                TURKISH,
                                HoconConfigurationLoader.builder()
                                        .path(Path.of("src", "main", "resources", "messages", "messages_tr.conf"))
                                        .build()
                                        .load()),
                        TURKISH),
                LocaleSource.ofDefault(TURKISH));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a word written as a key is read in the reader's language, and any other word stands as written")
    void aKeyIsRead() {
        assertThat(EntryWords.of("@feel-kind.weather", turkish, reader)).isEqualTo("hava");
        assertThat(EntryWords.of("Gold veined floor", turkish, reader)).isEqualTo("Gold veined floor");
        assertThat(EntryWords.of("@ not a key", turkish, reader)).isEqualTo("@ not a key");
        assertThat(EntryWords.of("@", turkish, reader)).isEqualTo("@");
        assertThat(EntryWords.of("@nobody.wrote.this", turkish, reader))
                .describedAs("a missing line reads as its path, which is how an operator finds it")
                .isEqualTo("nobody.wrote.this");
    }

    @Test
    @DisplayName("each kind of feel reads in Turkish, and no two read alike")
    void everyKindHasAWord() {
        List<String> words = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            words.add(KindWords.of(kind, turkish, reader));
        }

        assertThat(words).doesNotHaveDuplicates().doesNotContain("music", "ambience", "time", "weather", "hologram");
    }

    @Test
    @DisplayName("no catalogue word reaches a message without its mark being read")
    void noWordIsHandedOnRaw() throws IOException {
        List<String> raw = new ArrayList<>();
        try (Stream<Path> walking = Files.walk(MAIN)) {
            for (Path file :
                    walking.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (RAW.matcher(Files.readString(file, StandardCharsets.UTF_8)).find()) {
                    raw.add(file.getFileName().toString());
                }
            }
        }

        assertThat(raw)
                .describedAs("a word an operator wrote as @some.key reached the player as those characters")
                .isEmpty();
    }
}
