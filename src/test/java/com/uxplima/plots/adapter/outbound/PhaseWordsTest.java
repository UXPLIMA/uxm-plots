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

import com.uxplima.plots.domain.contest.ContestPhase;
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
 * Every phase of a contest has a word in the reader's language, and no phase reaches a message as its id.
 *
 * <p>The contest bar said "building" over a Turkish countdown, and six other places wrote the id the same way.
 */
final class PhaseWordsTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    /** A phase handed to a message as its id. */
    private static final Pattern RAW =
            Pattern.compile("Text\\.placeholder\\(\\s*\"phase\",\\s*[\\w.()]+\\.id\\(\\)\\)");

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
    @DisplayName("each phase reads in Turkish, and no two phases read alike")
    void everyPhaseHasAWord() throws IOException {
        Messages turkish = new Messages(
                MessageCatalogLoader.fromNodes(
                        Map.of(
                                TURKISH,
                                HoconConfigurationLoader.builder()
                                        .path(Path.of("src", "main", "resources", "messages", "messages_tr.conf"))
                                        .build()
                                        .load()),
                        TURKISH),
                LocaleSource.ofDefault(TURKISH));
        List<String> words = new ArrayList<>();
        for (ContestPhase phase : ContestPhase.values()) {
            words.add(PhaseWords.of(phase, turkish, reader));
        }

        assertThat(words)
                .doesNotHaveDuplicates()
                .doesNotContain("announced", "building", "locked", "judging", "closed");
        assertThat(PhaseWords.of(ContestPhase.BUILDING, turkish, reader)).isEqualTo("inşa ediliyor");
    }

    @Test
    @DisplayName("no phase reaches a message as its id")
    void noPhaseIsItsId() throws IOException {
        List<String> raw = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(Path.of("src", "main", "java"))) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (RAW.matcher(Files.readString(file, StandardCharsets.UTF_8)).find()) {
                    raw.add(file.getFileName().toString());
                }
            }
        }

        assertThat(raw).describedAs("write it with PhaseWords").isEmpty();
        assertThat(RAW.matcher("Text.placeholder(\"phase\", phase.phase().id())")
                        .find())
                .isTrue();
    }
}
