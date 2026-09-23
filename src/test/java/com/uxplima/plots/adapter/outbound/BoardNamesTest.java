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

import com.uxplima.plots.domain.board.BoardKind;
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

/** Every board has a name in the reader's language, and the chat heading uses it rather than the board's id. */
final class BoardNamesTest {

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
    @DisplayName("each board reads in Turkish, and no two read alike")
    void everyBoardHasAName() throws IOException {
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
        List<String> names = new ArrayList<>();
        for (BoardKind board : BoardKind.values()) {
            names.add(BoardNames.of(board, messages, reader));
        }

        assertThat(names).doesNotHaveDuplicates().doesNotContain("rating", "trending", "visits", "tips", "level");
        assertThat(BoardNames.of(BoardKind.RATING, messages, reader)).isEqualTo("En yüksek puanlı");
    }

    @Test
    @DisplayName("the chat heading of a board is its name, not its id")
    void theHeadingIsTheName() throws IOException {
        String command = Files.readString(
                Path.of(
                        "src",
                        "main",
                        "java",
                        "com",
                        "uxplima",
                        "plots",
                        "adapter",
                        "inbound",
                        "command",
                        "PlotCommand.java"),
                StandardCharsets.UTF_8);

        assertThat(Pattern.compile("Text\\.placeholder\\(\\s*\"board\",\\s*[\\w.()]+\\.id\\(\\)\\)")
                        .matcher(command)
                        .find())
                .describedAs("the heading wrote rating, the word a command takes")
                .isFalse();
    }
}
