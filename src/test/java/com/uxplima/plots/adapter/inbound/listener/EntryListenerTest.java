package com.uxplima.plots.adapter.inbound.listener;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.player.PlayerMoveEvent;

import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/**
 * A plot whose owner has closed it.
 *
 * <p>The flag is the one an owner reaches for when a build is not ready to be seen, and it has to hold
 * against walking as well as against a teleport: a plot that refuses a visit command and lets anybody
 * stroll in over the wall is a plot that is not closed.
 *
 * <p>The grid is a plot of eight with a road of two, so plot (0, 0) runs from 0 to 7 and the road is 8
 * and 9.
 */
final class EntryListenerTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private static final PlotId PLOT = PlotId.of("creative", 0, 0);

    private final UUID owner = UUID.randomUUID();
    private final These plots = new These();

    private ServerMock server;
    private World creative;
    private PlayerMock walker;
    private EntryListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        creative = server.addSimpleWorld("creative");
        walker = server.addPlayer();
        PlotLocations where = new PlotLocations(new OneWorld());
        listener = new EntryListener(
                new PlotFlagLookup(where, plots, (plot, flag) -> false),
                (player, at) -> where.plotAt(at)
                        .flatMap(plots::find)
                        .map(plot -> plot.may(player.getUniqueId(), com.uxplima.plots.domain.TrustGrade.BUILD))
                        .orElse(true));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a stranger is stopped at the wall of a closed plot")
    void astrangerIsStopped() {
        plots.given(Plot.claimedBy(PLOT, owner, Instant.EPOCH).withFlag(PlotFlag.ENTRY, false));

        PlayerMoveEvent move = new PlayerMoveEvent(walker, at(9, 3), at(7, 3));
        listener.onMove(move);

        assertThat(move.isCancelled())
                .describedAs("a plot that refuses a visit command and lets anybody stroll in over the wall"
                        + " is a plot that is not closed")
                .isTrue();
    }

    @Test
    @DisplayName("the owner walks into their own closed plot")
    void theownerWalksIn() {
        plots.given(Plot.claimedBy(PLOT, walker.getUniqueId(), Instant.EPOCH).withFlag(PlotFlag.ENTRY, false));

        PlayerMoveEvent move = new PlayerMoveEvent(walker, at(9, 3), at(7, 3));
        listener.onMove(move);

        assertThat(move.isCancelled())
                .describedAs("a flag meant to keep strangers out that locked the owner out of their own"
                        + " build would be the first thing anybody reported")
                .isFalse();
    }

    @Test
    @DisplayName("an open plot lets everybody in")
    void anopenPlotIsOpen() {
        plots.given(Plot.claimedBy(PLOT, owner, Instant.EPOCH));

        PlayerMoveEvent move = new PlayerMoveEvent(walker, at(9, 3), at(7, 3));
        listener.onMove(move);

        assertThat(move.isCancelled()).isFalse();
    }

    @Test
    @DisplayName("somebody already inside is not thrown out by the flag")
    void somebodyInsideStays() {
        plots.given(Plot.claimedBy(PLOT, owner, Instant.EPOCH).withFlag(PlotFlag.ENTRY, false));

        PlayerMoveEvent move = new PlayerMoveEvent(walker, at(3, 3), at(4, 3));
        listener.onMove(move);

        assertThat(move.isCancelled())
                .describedAs("the flag stops people coming in, and walking about is not coming in")
                .isFalse();
    }

    @Test
    @DisplayName("a step that changes no block is answered without asking anything")
    void astepThatChangesNoBlock() {
        plots.given(Plot.claimedBy(PLOT, owner, Instant.EPOCH).withFlag(PlotFlag.ENTRY, false));

        Location same = at(9, 3);
        PlayerMoveEvent move = new PlayerMoveEvent(walker, same, same.clone());
        listener.onMove(move);

        assertThat(move.isCancelled())
                .describedAs("a move event fires several times a second for a player standing still, and"
                        + " answering the whole question for each would cost more than everything this"
                        + " guards")
                .isFalse();
    }

    @Test
    @DisplayName("a closed plot is closed to walking, not only to the visit command")
    void aclosedPlotIsClosedToWalking() {
        plots.given(Plot.claimedBy(PLOT, owner, Instant.EPOCH)
                .withListing(com.uxplima.plots.domain.PlotListing.DEFAULT.withPolicy(
                        com.uxplima.plots.domain.VisitPolicy.CLOSED)));

        PlayerMoveEvent move = new PlayerMoveEvent(walker, at(9, 3), at(7, 3));
        listener.onMove(move);

        assertThat(move.isCancelled())
                .describedAs("a policy one command enforces is a policy with three ways round it: walk"
                        + " over the wall, throw a pearl over it, or eat a chorus fruit through it")
                .isTrue();
    }

    @Test
    @DisplayName("a trusted only plot admits the crew and nobody else")
    void atrustedOnlyPlotAdmitsTheCrew() {
        plots.given(Plot.claimedBy(PLOT, owner, Instant.EPOCH)
                .withListing(com.uxplima.plots.domain.PlotListing.DEFAULT.withPolicy(
                        com.uxplima.plots.domain.VisitPolicy.TRUSTED)));

        PlayerMoveEvent stranger = new PlayerMoveEvent(walker, at(9, 3), at(7, 3));
        listener.onMove(stranger);

        assertThat(stranger.isCancelled()).isTrue();

        plots.given(plots.find(PLOT)
                .orElseThrow()
                .withMember(walker.getUniqueId(), java.util.Set.of(com.uxplima.plots.domain.TrustGrade.INTERACT)));
        PlayerMoveEvent crew = new PlayerMoveEvent(walker, at(9, 3), at(7, 3));
        listener.onMove(crew);

        assertThat(crew.isCancelled()).isFalse();
    }

    @Test
    @DisplayName("a banned player cannot walk in either")
    void abannedPlayerCannotWalkIn() {
        plots.given(Plot.claimedBy(PLOT, owner, Instant.EPOCH).withBan(walker.getUniqueId()));

        PlayerMoveEvent move = new PlayerMoveEvent(walker, at(9, 3), at(7, 3));
        listener.onMove(move);

        assertThat(move.isCancelled())
                .describedAs(
                        "a ban keeps a player out whatever else they hold, and walking is something" + " they hold")
                .isTrue();
    }

    @Test
    @DisplayName("an ender pearl is a wall hop with extra steps")
    void anenderPearlIsStopped() {
        plots.given(Plot.claimedBy(PLOT, owner, Instant.EPOCH)
                .withListing(com.uxplima.plots.domain.PlotListing.DEFAULT.withPolicy(
                        com.uxplima.plots.domain.VisitPolicy.CLOSED)));

        org.bukkit.event.player.PlayerTeleportEvent pearl = new org.bukkit.event.player.PlayerTeleportEvent(
                walker, at(9, 3), at(3, 3), org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.ENDER_PEARL);
        listener.onTeleport(pearl);

        assertThat(pearl.isCancelled()).isTrue();
    }

    @Test
    @DisplayName("a chorus fruit is the same question asked another way")
    void achorusFruitIsStopped() {
        // CONSUMABLE_EFFECT is what a chorus fruit arrives as now: the cause of its own name is
        // deprecated for removal. The listener names no cause at all, which is why it did not have to
        // change when the server renamed one.
        plots.given(Plot.claimedBy(PLOT, owner, Instant.EPOCH).withFlag(PlotFlag.ENTRY, false));

        org.bukkit.event.player.PlayerTeleportEvent fruit = new org.bukkit.event.player.PlayerTeleportEvent(
                walker,
                at(9, 3),
                at(3, 3),
                org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT);
        listener.onTeleport(fruit);

        assertThat(fruit.isCancelled()).isTrue();
    }

    private Location at(int x, int z) {
        return new Location(creative, x + 0.5d, 64.0d, z + 0.5d);
    }

    /** The one plot world this test runs on. */
    private static final class OneWorld implements PlotWorlds {

        @Override
        public Optional<PlotWorldSpec> find(String world) {
            return SPEC.world().equals(world) ? Optional.of(SPEC) : Optional.empty();
        }

        @Override
        public List<PlotWorldSpec> all() {
            return List.of(SPEC);
        }
    }

    /** Whatever the test claimed. */
    private static final class These implements PlotRepository {

        private final java.util.Map<PlotId, Plot> claimed = new java.util.HashMap<>();

        void given(Plot plot) {
            claimed.put(plot.id(), plot);
        }

        @Override
        public Optional<Plot> find(PlotId id) {
            return Optional.ofNullable(claimed.get(id));
        }

        @Override
        public void save(Plot plot) {
            claimed.put(plot.id(), plot);
        }

        @Override
        public void delete(PlotId id) {
            claimed.remove(id);
        }

        @Override
        public java.util.List<com.uxplima.plots.domain.Plot> named(String name) {

            return java.util.List.of();
        }

        @Override
        public List<Plot> all() {
            return List.copyOf(claimed.values());
        }

        @Override
        public List<Plot> ownedBy(UUID player) {
            return claimed.values().stream()
                    .filter(plot -> plot.isOwner(player))
                    .toList();
        }

        @Override
        public int countEverywhere(UUID player) {
            return ownedBy(player).size();
        }

        @Override
        public int countIn(UUID player, String world) {
            return (int) ownedBy(player).stream()
                    .filter(plot -> plot.id().world().equals(world))
                    .count();
        }
    }
}
