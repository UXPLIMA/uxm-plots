package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlayerDirectory;
import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.application.BuildSessions;
import com.uxplima.plots.domain.BuildSession;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.spec.ClickKind;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * The sessions window joins first and travels second, and counts down without going below nought.
 *
 * <p>A player sent to a plot whose session refused them would stand on a build they cannot touch, reading why only
 * after they arrived. So the travel waits on the join, and a refusal leaves them where they were.
 */
final class SessionsMenuTest {

    private static final PlotId PLOT = PlotId.of("creative", 2, 1);
    private static final Instant NOW = Instant.parse("2026-09-23T12:00:00Z");

    private final MenuBindings bindings = new MenuBindings();
    private final BuildSessions sessions = Mockito.mock(BuildSessions.class);
    private final PlotTravel travel = Mockito.mock(PlotTravel.class);
    private final BuildSession open =
            BuildSession.opened(PLOT, UUID.randomUUID(), NOW.minus(Duration.ofMinutes(10)), Duration.ofMinutes(30));

    private Player guest;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        guest = Mockito.mock(Player.class);
        Mockito.when(guest.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(guest.locale()).thenReturn(Locale.ENGLISH);
        Mockito.when(sessions.allOpen()).thenReturn(List.of(open));
        new SessionsMenu(
                bindings,
                Mockito.mock(Windows.class),
                sessions,
                new PlotReplies(
                        new Messages(
                                MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                                LocaleSource.ofDefault(Locale.ENGLISH)),
                        new PlayerDirectory(server),
                        (plot, flag) -> false,
                        plot -> false,
                        NOPLogger.NOP_LOGGER,
                        branch -> "/plot " + branch),
                travel,
                new DirectScheduler(),
                UUID::toString,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a join that takes sends the guest to the plot")
    void aJoinTravels() {
        Mockito.when(sessions.join(Mockito.any(), Mockito.eq(PLOT))).thenReturn(new BuildSessions.Outcome.Joined(open));

        join();

        Mockito.verify(travel).goToPlot(guest, PLOT);
    }

    @Test
    @DisplayName("a join that is refused leaves the guest where they were")
    void aRefusalStays() {
        Mockito.when(sessions.join(Mockito.any(), Mockito.eq(PLOT))).thenReturn(new BuildSessions.Outcome.Full(4));

        join();

        Mockito.verifyNoInteractions(travel);
    }

    @Test
    @DisplayName("a row counts the minutes left, and a session past its end reads nought rather than minus")
    void theCountdown() {
        BuildSession ended =
                BuildSession.opened(PLOT, UUID.randomUUID(), NOW.minus(Duration.ofHours(2)), Duration.ofMinutes(30));

        assertThat(left(open)).isEqualTo("20");
        assertThat(left(ended)).isEqualTo("0");
    }

    private void join() {
        bindings.action("plots:session-join")
                .orElseThrow()
                .accept(new MenuActionContext(
                        MenuContext.of(guest, null, 0).withEntry(open), guest, ClickKind.LEFT, Map.of()));
    }

    private String left(BuildSession session) {
        return bindings.placeholder("session_left")
                .orElseThrow()
                .apply(MenuContext.of(guest, null, 0).withEntry(session));
    }
}
