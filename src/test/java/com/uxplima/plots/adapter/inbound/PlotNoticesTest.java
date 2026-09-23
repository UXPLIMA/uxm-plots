package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.testing.DirectScheduler;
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
 * Who hears that a plot's redstone was switched off, or that its work is waiting for the server.
 *
 * <p>Requirement nineteen: the owner is told and a staff notice names the plot. A lag machine nobody is told
 * about is rebuilt tomorrow, and a reset that goes quiet is typed again and queued twice. The owner reads their
 * operator's effect list or the shipped line; staff read a line naming the plot; nobody else reads anything.
 */
final class PlotNoticesTest {

    private final PlotId plot = PlotId.of("creative", 2, 3);

    private ServerMock server;
    private PlayerMock owner;
    private PlayerMock staff;
    private PlayerMock passerBy;
    private Plot claimed;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        owner = server.addPlayer();
        staff = server.addPlayer();
        passerBy = server.addPlayer();
        staff.addAttachment(MockBukkit.createMockPlugin(), LagNotices.NODE, true);
        claimed = Plot.claimedBy(plot, owner.getUniqueId(), Instant.EPOCH);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a paused plot is told to its owner and to staff by name, and to nobody else")
    void aPauseIsTold() {
        new LagNotices(only(claimed), server, messages(), effects(), new DirectScheduler(), List::of).paused(plot);

        assertThat(read(owner)).anyMatch(line -> line.contains("running too fast") && line.contains(plot.toString()));
        assertThat(read(staff)).anyMatch(line -> line.contains("switched off") && line.contains(plot.toString()));
        assertThat(read(passerBy)).isEmpty();
    }

    @Test
    @DisplayName("held work is told to the owner alone, once")
    void heldWorkIsToldToTheOwner() {
        new WorkNotices(only(claimed), server, messages(), effects(), new DirectScheduler(), List::of).held(plot);

        assertThat(read(owner))
                .singleElement()
                .satisfies(line -> assertThat(line).contains("waiting for the server"));
        assertThat(read(staff))
                .describedAs("work on a plot is its owner's business")
                .isEmpty();
        assertThat(read(passerBy)).isEmpty();
    }

    @Test
    @DisplayName("a hold that flickers is told once a minute, however many times the work stops")
    void aFlickeringHoldIsOneLine() {
        java.time.Instant start = Instant.parse("2026-09-23T10:00:00Z");
        Instant[] now = {start};
        java.time.Clock clock = new java.time.Clock() {
            @Override
            public java.time.ZoneId getZone() {
                return java.time.ZoneOffset.UTC;
            }

            @Override
            public java.time.Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now[0];
            }
        };
        WorkNotices notices =
                new WorkNotices(only(claimed), server, messages(), effects(), new DirectScheduler(), List::of, clock);

        notices.held(plot);
        now[0] = start.plusSeconds(20);
        notices.held(plot);
        assertThat(read(owner))
                .describedAs("the owner who had just claimed a plot read the same line twice for one wall")
                .hasSize(1);

        now[0] = start.plus(WorkNotices.QUIET).plusSeconds(1);
        notices.held(plot);
        assertThat(read(owner)).describedAs("a minute on it is news again").hasSize(1);
    }

    private Messages messages() {
        return new Messages(
                MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH), LocaleSource.ofDefault(Locale.ENGLISH));
    }

    private Effects effects() {
        return new Effects(NOPLogger.NOP_LOGGER, server, new DirectScheduler(), () -> null);
    }

    private static List<String> read(PlayerMock player) {
        List<String> lines = new ArrayList<>();
        for (String line = player.nextMessage(); line != null; line = player.nextMessage()) {
            lines.add(line);
        }
        return lines;
    }

    private static PlotRepository only(Plot claimed) {
        return new PlotRepository() {
            @Override
            public Optional<Plot> find(PlotId id) {
                return claimed.id().equals(id) ? Optional.of(claimed) : Optional.empty();
            }

            @Override
            public List<Plot> named(String name) {
                return List.of();
            }

            @Override
            public List<Plot> all() {
                return List.of(claimed);
            }

            @Override
            public List<Plot> ownedBy(UUID ownerId) {
                return List.of();
            }

            @Override
            public int countIn(UUID ownerId, String world) {
                return 0;
            }

            @Override
            public int countEverywhere(UUID ownerId) {
                return 0;
            }

            @Override
            public void save(Plot plot) {}

            @Override
            public void delete(PlotId id) {}
        };
    }
}
