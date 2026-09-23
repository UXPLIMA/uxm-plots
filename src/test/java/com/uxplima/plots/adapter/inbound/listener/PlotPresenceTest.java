package com.uxplima.plots.adapter.inbound.listener;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.player.PlayerTeleportEvent;

import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/**
 * Walking across a merged build is being in one build the whole time.
 *
 * <p>A rating asks how long somebody has stood in the build, by the build's own id. Noted by square, the clock
 * restarted at every road a walk crossed, and anybody standing anywhere but the root read as never having
 * been there.
 */
final class PlotPresenceTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final PlotId root = PlotId.of("creative", 0, 0);
    private final PlotId member = PlotId.of("creative", 1, 0);

    private Instant now = Instant.parse("2026-09-23T12:00:00Z");

    private World creative;
    private PlayerMock visitor;
    private PlotPresence presence;

    @BeforeEach
    void setUp() {
        creative = MockBukkit.mock().addSimpleWorld("creative");
        visitor = MockBukkit.getMock().addPlayer();
        PlotLocations where =
                new PlotLocations(worlds(), (one, other) -> Set.of(root, member).containsAll(Set.of(one, other)));
        presence = new PlotPresence(where, clock(), square -> square.equals(member) ? root : square);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("crossing into another square of the same build keeps the time spent in it")
    void aMergeIsOnePlaceToStand() {
        goTo(3.5d);
        now = now.plus(Duration.ofSeconds(20));
        goTo(8.5d);
        now = now.plus(Duration.ofSeconds(20));
        goTo(13.5d);

        assertThat(presence.at(visitor.getUniqueId())).contains(root);
        assertThat(presence.secondsIn(visitor.getUniqueId(), root))
                .describedAs("forty seconds in the build, across its road and onto its other square")
                .isEqualTo(40L);
    }

    private void goTo(double x) {
        Location to = new Location(creative, x, 64.0d, 3.5d);
        presence.onTeleport(new PlayerTeleportEvent(visitor, visitor.getLocation(), to));
    }

    private Clock clock() {
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now;
            }
        };
    }

    private static PlotWorlds worlds() {
        return new PlotWorlds() {
            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return SPEC.world().equals(world) ? Optional.of(SPEC) : Optional.empty();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return List.of(SPEC);
            }
        };
    }
}
