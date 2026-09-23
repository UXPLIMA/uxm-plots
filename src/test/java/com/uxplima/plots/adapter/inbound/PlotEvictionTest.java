package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.World;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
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

/**
 * Somebody banned while they stand in a plot is put out of it.
 *
 * <p>Requirement twelve says a ban keeps a player out. The entrance refused a banned player on the way in, and
 * walking about inside is not coming in, so somebody banned while they stood in the build stayed there.
 */
final class PlotEvictionTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final PlotId plot = PlotId.of("creative", 0, 0);
    private final Map<UUID, PlotId> where = new HashMap<>();

    private World creative;
    private PlayerMock banned;
    private PlotEviction eviction;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        creative = server.addSimpleWorld("creative");
        banned = server.addPlayer();
        banned.teleport(new Location(creative, 3.5d, 64.0d, 3.5d));
        Plot claimed = Plot.claimedBy(plot, UUID.randomUUID(), Instant.EPOCH);
        eviction = new PlotEviction(
                server,
                standing(),
                plots(claimed),
                worlds(),
                new DirectScheduler(),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                (player, to) -> java.util.concurrent.CompletableFuture.completedFuture(player.teleport(to)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("standing in the plot, they are put on the road beside it")
    void theyArePutOut() {
        where.put(banned.getUniqueId(), plot);

        eviction.putOut(banned.getUniqueId(), plot);

        Location now = banned.getLocation();
        assertThat(SPEC.grid().plotAt(now.getBlockX(), now.getBlockZ()))
                .describedAs("off the plot and onto the road, which belongs to nobody")
                .isEmpty();
    }

    @Test
    @DisplayName("in a merged build, they are put on the road past its last square and not in the build")
    void aMergeIsLeftWhole() {
        Plot claimed = Plot.claimedBy(plot, UUID.randomUUID(), Instant.EPOCH);
        PlotId east = PlotId.of("creative", 1, 0);
        ServerMock server = MockBukkit.getMock();
        PlotEviction merged = new PlotEviction(
                server,
                standing(),
                plots(claimed, east),
                worlds(),
                new DirectScheduler(),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                (player, to) -> java.util.concurrent.CompletableFuture.completedFuture(player.teleport(to)));
        where.put(banned.getUniqueId(), plot);

        merged.putOut(banned.getUniqueId(), plot);

        Location now = banned.getLocation();
        assertThat(now.getBlockX())
                .describedAs("the road between the two squares was opened by the merge and is the build's")
                .isGreaterThan(SPEC.grid().bounds(east.coordinates()).maxX());
        assertThat(SPEC.grid().plotAt(now.getBlockX(), now.getBlockZ())).isEmpty();
    }

    @Test
    @DisplayName("standing anywhere else, they are left where they are")
    void elsewhereIsLeftAlone() {
        eviction.putOut(banned.getUniqueId(), plot);

        assertThat(banned.getLocation().getBlockX()).isEqualTo(3);
        assertThat(banned.getLocation().getBlockZ()).isEqualTo(3);
    }

    private Standing standing() {
        return new Standing() {
            @Override
            public long secondsIn(UUID player, PlotId in) {
                return 0;
            }

            @Override
            public Map<UUID, PlotId> everyone() {
                return Map.copyOf(where);
            }

            @Override
            public Optional<PlotId> at(UUID player) {
                return Optional.ofNullable(where.get(player));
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

    /** One plot, and the squares merged into it, which answer with it as the merged view does. */
    private static PlotRepository plots(Plot only, PlotId... members) {
        return new PlotRepository() {
            @Override
            public Optional<Plot> find(PlotId id) {
                return only.id().equals(id) || List.of(members).contains(id) ? Optional.of(only) : Optional.empty();
            }

            @Override
            public List<Plot> named(String name) {
                return List.of();
            }

            @Override
            public List<Plot> all() {
                return List.of(only);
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
