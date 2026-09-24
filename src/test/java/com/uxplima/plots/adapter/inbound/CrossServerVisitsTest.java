package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import com.uxplima.plots.application.port.AcrossServers;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.across.Handoff;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * Sending somebody to a plot on another server, and putting them on it when they land.
 *
 * <p>The note is written before the proxy is asked to move them, because a proxy moves a player in
 * milliseconds; nobody is sent to a server that has not said it runs the world; and a note that has waited too
 * long is a transfer that failed, not a teleport to make a week later.
 */
final class CrossServerVisitsTest {

    private static final Instant NOW = Instant.parse("2026-09-23T12:00:00Z");

    private final PlotId plot = PlotId.of("survival-plots", 2, 3);
    private final UUID travellerId = UUID.randomUUID();

    /** What the estate knows and what it was told, in order. */
    private final List<String> estateSaw = new ArrayList<>();

    private Optional<String> whoHas = Optional.of("plots-2");
    private Optional<Handoff> waiting = Optional.empty();

    private final Player traveller = Mockito.mock(Player.class);
    private final Plugin plugin = Mockito.mock(Plugin.class);
    private CrossServerVisits visits;

    @BeforeEach
    void setUp() {
        Mockito.when(traveller.getUniqueId()).thenReturn(travellerId);
        Mockito.when(traveller.getName()).thenReturn("traveller");
        Mockito.when(traveller.locale()).thenReturn(Locale.ENGLISH);
        Mockito.doAnswer(asked -> estateSaw.add("connect"))
                .when(traveller)
                .sendPluginMessage(Mockito.any(), Mockito.any(), Mockito.any());
        visits = new CrossServerVisits(
                plugin,
                estate(),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                () -> Duration.ofMinutes(1),
                Clock.fixed(NOW, ZoneOffset.UTC),
                NOPLogger.NOP_LOGGER);
    }

    @Test
    @DisplayName("the note is left before the proxy is asked to move them")
    void theNoteComesFirst() {
        assertThat(visits.send(traveller, plot)).isTrue();

        assertThat(estateSaw)
                .describedAs("a note written after the move is a note for a transfer that has already happened")
                .containsExactly("note " + plot, "connect");
    }

    @Test
    @DisplayName("nobody is sent when no server says it runs the world, and no note is left")
    void nowhereSendsNobody() {
        whoHas = Optional.empty();

        assertThat(visits.send(traveller, plot)).isFalse();
        assertThat(estateSaw).isEmpty();
    }

    @Test
    @DisplayName("a fresh note puts them on the plot, and an old one does not")
    void onlyAFreshNoteIsFollowed() {
        List<PlotId> taken = new ArrayList<>();
        waiting = Optional.of(new Handoff(travellerId, plot, NOW.minusSeconds(10)));
        visits.arrived(traveller, (who, where) -> taken.add(where));

        waiting = Optional.of(new Handoff(travellerId, plot, NOW.minus(Duration.ofHours(1))));
        visits.arrived(traveller, (who, where) -> taken.add(where));

        waiting = Optional.empty();
        visits.arrived(traveller, (who, where) -> taken.add(where));

        assertThat(taken)
                .describedAs("a note an hour old is a transfer that failed, and nobody would know why they moved")
                .containsExactly(plot);
    }

    @Test
    @DisplayName("the proxy is asked on the channel a player's connection registers behind it")
    void theProxyIsAskedOnItsOwnChannel() {
        visits.send(traveller, plot);

        // A server drops a plugin message on a channel the connection has not registered, and behind Velocity the
        // connection registers BungeeCord: sent on bungeecord:main, the visit said "taking you" and nobody moved.
        Mockito.verify(traveller).sendPluginMessage(Mockito.eq(plugin), Mockito.eq("BungeeCord"), Mockito.any());
    }

    @Test
    @DisplayName("a note is followed only on the server that holds the plot's world")
    void aNoteElsewhereIsDropped() {
        List<PlotId> taken = new ArrayList<>();
        waiting = Optional.of(new Handoff(travellerId, plot, NOW.minusSeconds(10)));

        visits.arrived(traveller, world -> false, (who, where) -> taken.add(where));

        // Somebody sent from the hub who came back to the hub was sent off again on a login they made to stay.
        assertThat(taken).isEmpty();
    }

    private AcrossServers estate() {
        return new AcrossServers() {
            @Override
            public void hereIAm(String server, Collection<String> worlds) {}

            @Override
            public Optional<String> whoHas(String world) {
                return whoHas;
            }

            @Override
            public void onTheirWay(Handoff handoff) {
                estateSaw.add("note " + handoff.plot());
            }

            @Override
            public Optional<Handoff> arriving(UUID player) {
                return waiting;
            }

            @Override
            public int worldsKnown() {
                return 0;
            }
        };
    }
}
