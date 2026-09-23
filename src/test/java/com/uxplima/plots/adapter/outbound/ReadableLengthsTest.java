package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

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
 * A length of time is written in the reader's units, and no length is spelt in English units in the code.
 *
 * <p>A rent read "7d 0h" to every player, and the contest bar the same, from two copies of one formatter.
 */
final class ReadableLengthsTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    /** A number glued to an English unit letter in code, which is how both copies wrote one. */
    private static final Pattern SPELT = Pattern.compile("\\+ \"[dhms]\"|\"[dhms] \" \\+|\\+ \"[dhms] \"");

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
    @DisplayName("two parts at most, largest first, in the reader's units")
    void twoPartsInTheReadersUnits() throws IOException {
        Messages english = new Messages(
                MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH), LocaleSource.ofDefault(Locale.ENGLISH));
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
        Duration week = Duration.ofDays(7);

        assertThat(ReadableLengths.of(week, english, reader)).isEqualTo("7d 0h");
        assertThat(ReadableLengths.of(week, turkish, reader)).isEqualTo("7g 0sa");
        assertThat(ReadableLengths.of(Duration.ofMinutes(125), turkish, reader)).isEqualTo("2sa 5dk");
        assertThat(ReadableLengths.of(Duration.ofSeconds(45), turkish, reader)).isEqualTo("45sn");
        assertThat(ReadableLengths.of(Duration.ofSeconds(-5), english, reader))
                .describedAs("a length already past reads as nothing left, not as minus five seconds")
                .isEqualTo("0s");
    }

    @Test
    @DisplayName("no length is spelt with an English unit in the code")
    void noLengthIsSpeltInEnglish() throws IOException {
        List<String> spelt = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(Path.of("src", "main", "java"))) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file, StandardCharsets.UTF_8);
                if (SPELT.matcher(code).find()) {
                    spelt.add(file.getFileName().toString());
                }
            }
        }

        assertThat(spelt).describedAs("write a length with ReadableLengths").isEmpty();
        assertThat(SPELT.matcher("return days + \"d \" + hours + \"h\";").find())
                .isTrue();
    }
}
