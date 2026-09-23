package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import com.uxplima.plots.adapter.inbound.PlotTeleports;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.FindFreePlot;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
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
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * A visit to a plot whose owner shut the gate says so, instead of saying it could not be sent there.
 *
 * <p>The {@code entry} flag is enforced by the arrival listener, which cancels the teleport without a word, so a
 * visitor read only "You could not be sent there" and no reason. Found by a second bot visiting the first bot's
 * plot on a scratch server.
 */
final class AShutGateSaysSoTest {

    private static final PlotId PLOT = PlotId.of("creative", 0, 0);
    private static final PlotWorldSpec SHUT = Worlds.withFlags("creative", Map.of(PlotFlag.ENTRY, false), Set.of());

    private final PlotRepository plots = Mockito.mock(PlotRepository.class);
    private final PlotWorlds worlds = Mockito.mock(PlotWorlds.class);
    private final PlotTeleports teleports = Mockito.mock(PlotTeleports.class);

    private ServerMock server;
    private PlayerMock owner;
    private PlayerMock visitor;
    private PlotTravel travel;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        owner = server.addPlayer();
        visitor = server.addPlayer();
        Mockito.when(worlds.find("creative")).thenReturn(Optional.of(SHUT));
        Mockito.when(teleports.send(Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn(CompletableFuture.completedFuture(Boolean.TRUE));
        Messages messages = new Messages(
                MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH), LocaleSource.ofDefault(Locale.ENGLISH));
        travel = new PlotTravel(
                messages,
                new DirectScheduler(),
                plots,
                worlds,
                teleports,
                Mockito.mock(PluginSettings.class),
                Mockito.mock(FindFreePlot.class),
                Mockito.mock(PlotPurchases.class),
                new PlotReplies(
                        messages,
                        new PlayerDirectory(server),
                        (id, flag) -> false,
                        id -> false,
                        NOPLogger.NOP_LOGGER,
                        branch -> "/plot " + branch),
                () -> Mockito.mock(com.uxplima.plots.adapter.inbound.CrossServerVisits.class));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a stranger at a shut gate is told the owner is letting nobody in, and is not sent")
    void aStrangerIsToldWhy() {
        own(Plot.claimedBy(PLOT, owner.getUniqueId(), Instant.EPOCH));

        travel.goToPlot(visitor, PLOT);

        assertThat(read(visitor)).singleElement().asString().contains("not letting anybody in");
        Mockito.verify(teleports, Mockito.never()).send(Mockito.any(), Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("whoever may build there passes the shut gate, the same people the arrival listener lets past")
    void aBuilderPasses() {
        own(Plot.claimedBy(PLOT, owner.getUniqueId(), Instant.EPOCH)
                .withMember(visitor.getUniqueId(), Set.of(TrustGrade.BUILD)));

        travel.goToPlot(visitor, PLOT);

        Mockito.verify(teleports).send(visitor, SHUT, PLOT);
    }

    @Test
    @DisplayName("the tour can ask without a word whether a voter would be let in")
    void theTourAsksQuietly() {
        own(Plot.claimedBy(PLOT, owner.getUniqueId(), Instant.EPOCH));

        // The vote tour asks this of every entry it could offer, and a line for each shut one would be a wall of
        // refusals; it went to the shut one anyway and handed the voter a card for a build they could not enter.
        assertThat(travel.mayEnter(visitor, PLOT)).isFalse();
        assertThat(travel.mayEnter(owner, PLOT)).isTrue();
        assertThat(read(visitor)).isEmpty();
    }

    private void own(Plot plot) {
        Mockito.when(plots.find(PLOT)).thenReturn(Optional.of(plot));
    }

    private static List<String> read(PlayerMock player) {
        List<String> lines = new ArrayList<>();
        for (String line = player.nextMessage(); line != null; line = player.nextMessage()) {
            lines.add(line);
        }
        return lines;
    }
}
