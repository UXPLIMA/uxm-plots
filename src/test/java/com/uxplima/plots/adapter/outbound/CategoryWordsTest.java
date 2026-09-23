package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Map;

import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.spongepowered.configurate.BasicConfigurationNode;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;

/**
 * A scoring category reads as its line in the reader's language, or as its id when nobody wrote one.
 *
 * <p>A contest with no categories scores one row, {@code overall}, and the card drew that id in every language.
 */
final class CategoryWordsTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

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
    @DisplayName("the row every card has reads in the shipped Turkish, and a category with a line reads as the line")
    void aCategoryReadsAsItsLine() throws java.io.IOException {
        Messages turkish = new Messages(
                MessageCatalogLoader.fromNodes(
                        Map.of(
                                TURKISH,
                                org.spongepowered.configurate.hocon.HoconConfigurationLoader.builder()
                                        .path(java.nio.file.Path.of(
                                                "src", "main", "resources", "messages", "messages_tr.conf"))
                                        .build()
                                        .load()),
                        TURKISH),
                LocaleSource.ofDefault(TURKISH));

        assertThat(CategoryWords.of(ContestVote.OVERALL, turkish, reader)).isEqualTo("Genel");
    }

    @Test
    @DisplayName("a category an operator named and wrote a line for reads as the line, and one without reads as its id")
    void anOperatorsCategory() throws SerializationException {
        ConfigurationNode written = BasicConfigurationNode.root();
        written.node("category", "detail").set("Ayrıntı");
        Messages turkish = new Messages(
                MessageCatalogLoader.fromNodes(Map.of(TURKISH, written), TURKISH), LocaleSource.ofDefault(TURKISH));

        assertThat(CategoryWords.of("detail", turkish, reader)).isEqualTo("Ayrıntı");
        assertThat(CategoryWords.of("build", turkish, reader)).isEqualTo("build");
    }
}
