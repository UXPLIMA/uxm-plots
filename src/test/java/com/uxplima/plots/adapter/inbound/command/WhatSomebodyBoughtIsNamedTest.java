package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.shop.Offer;
import com.uxplima.plots.domain.shop.Unlock;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.slf4j.helpers.NOPLogger;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * What somebody bought is named by its word and its shelf, in the reader's language.
 *
 * <p>{@code /plot owned} answered "What you own: nothing yet" to a player standing on their own plot, because it
 * lists what they bought and not what they hold, and each line was the two ids a command takes, "music cat".
 */
final class WhatSomebodyBoughtIsNamedTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private PlayerMock reader;
    private PlotReplies replies;

    @BeforeEach
    void setUp() throws IOException {
        ServerMock server = MockBukkit.mock();
        reader = server.addPlayer();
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
        replies = new PlotReplies(
                turkish,
                new PlayerDirectory(server),
                (plot, flag) -> false,
                plot -> false,
                NOPLogger.NOP_LOGGER,
                branch -> "/plot " + branch);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("each thing bought reads as its word and its shelf, and one nobody sells any more as its id")
    void eachThingIsNamed() {
        UUID who = reader.getUniqueId();
        replies.owned(
                reader,
                List.of(
                        new Unlock(who, "floor", "gold-veined", Instant.EPOCH),
                        new Unlock(who, "music", "gone", Instant.EPOCH)),
                (kind, id) -> "gold-veined".equals(id)
                        ? Optional.of(new Offer(kind, id, "@catalogue.floor.gold-veined", "GOLD_BLOCK", "", null))
                        : Optional.empty());

        List<String> said = new ArrayList<>();
        for (String line = reader.nextMessage(); line != null; line = reader.nextMessage()) {
            said.add(line.replaceAll("§.", ""));
        }
        assertThat(said.get(0)).contains("Satın aldıkların");
        assertThat(said.get(1))
                .contains("Altın damarlı zemin")
                .contains("Zeminler")
                .doesNotContain("floor");
        assertThat(said.get(2)).contains("gone");
    }
}
