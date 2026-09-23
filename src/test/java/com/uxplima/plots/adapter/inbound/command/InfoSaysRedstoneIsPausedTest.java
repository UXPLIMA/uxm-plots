package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotScore;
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

/**
 * A plot whose redstone is switched off says so on its info page.
 *
 * <p>Requirement nineteen tells the owner once, the moment the plot is paused, and a line in chat scrolls
 * away. The limiter knew which plots were paused and nothing asked it, so the page an owner opens when their
 * machines go quiet said nothing about why.
 */
final class InfoSaysRedstoneIsPausedTest {

    private final PlotId plot = PlotId.of("creative", 0, 0);
    private final Set<PlotId> paused = new HashSet<>();

    private PlayerMock reader;
    private PlotReplies replies;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        reader = server.addPlayer();
        replies = new PlotReplies(
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new PlayerDirectory(server),
                (id, flag) -> false,
                paused::contains,
                NOPLogger.NOP_LOGGER,
                branch -> "/plot " + branch);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a paused plot's page says its redstone is switched off")
    void aPausedPlotSaysSo() {
        paused.add(plot);

        replies.info(reader, claimed(), PlotScore.of(0, 0.0d, 0.0d));

        assertThat(read()).anyMatch(line -> line.contains("switched off"));
    }

    @Test
    @DisplayName("a plot running as it should says nothing about its redstone")
    void aRunningPlotSaysNothing() {
        replies.info(reader, claimed(), PlotScore.of(0, 0.0d, 0.0d));

        assertThat(read()).noneMatch(line -> line.contains("switched off"));
    }

    private Plot claimed() {
        return Plot.claimedBy(plot, UUID.randomUUID(), Instant.EPOCH);
    }

    private List<String> read() {
        List<String> lines = new ArrayList<>();
        for (String line = reader.nextMessage(); line != null; line = reader.nextMessage()) {
            lines.add(line);
        }
        return lines;
    }
}
