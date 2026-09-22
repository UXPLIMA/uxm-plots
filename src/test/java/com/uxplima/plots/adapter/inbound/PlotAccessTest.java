package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.World;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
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
 * The one rule every protection listener reads.
 *
 * <p>It is tested against a real server rather than with a fake, because two of its answers are questions
 * to the platform: which world a location is in, and whether the player holds the bypass. A fake that
 * answered those would be testing the fake.
 *
 * <p>The grid is a plot of eight with a road of two, so plot (0, 0) runs from 0 to 7 and the road is 8 and
 * 9. Every coordinate below can be counted by hand.
 */
final class PlotAccessTest {

    private static final Instant NOW = Instant.parse("2026-09-21T12:00:00Z");

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private ServerMock server;
    private World creative;
    private World survival;
    private PlayerMock player;
    private TestRepository plots;
    private PlotAccess access;
    private PluginSettings.Protection protection;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        creative = server.addSimpleWorld("creative");
        survival = server.addSimpleWorld("survival");
        player = server.addPlayer();
        plots = new TestRepository();
        protection = settings(false, false);
        access = new PlotAccess(
                new PlotLocations(new OneWorld()),
                plots,
                () -> protection,
                new com.uxplima.plots.application.BuildSessions(
                        plots,
                        () -> new com.uxplima.plots.application.BuildSessions.Rules(java.time.Duration.ofHours(1), 8),
                        java.time.Clock.systemUTC()),
                new com.uxplima.plots.adapter.inbound.ContestFreeze(
                        new NoEntries(),
                        new com.uxplima.plots.adapter.outbound.contest.ContestFiles(
                                java.nio.file.Path.of("src", "main", "resources", "contests"),
                                java.time.ZoneOffset.UTC,
                                line -> {}),
                        java.time.Clock.systemUTC(),
                        (contest, since) -> true,
                        plot -> java.util.Optional.empty()),
                new com.uxplima.plots.adapter.inbound.ContestGround(
                        new NoEntries(), java.util.List::of, java.time.Clock.systemUTC()),
                new com.uxplima.plots.application.RentPlot(plots, new NoLettings(), java.time.Clock.systemUTC()));
    }

    /** A lettings store that holds nothing, which is every plot in this test. */
    private static final class NoLettings implements com.uxplima.plots.application.port.RentRepository {

        @Override
        public java.util.List<com.uxplima.plots.domain.sale.ForRent> allOffers() {
            return java.util.List.of();
        }

        @Override
        public java.util.Optional<com.uxplima.plots.domain.sale.ForRent> offerOn(com.uxplima.plots.domain.PlotId plot) {
            return java.util.Optional.empty();
        }

        @Override
        public void saveOffer(com.uxplima.plots.domain.sale.ForRent offer) {}

        @Override
        public void removeOffer(com.uxplima.plots.domain.PlotId plot) {}

        @Override
        public java.util.Optional<com.uxplima.plots.domain.sale.Tenancy> tenancyOn(
                com.uxplima.plots.domain.PlotId plot) {
            return java.util.Optional.empty();
        }

        @Override
        public java.util.List<com.uxplima.plots.domain.sale.Tenancy> tenanciesOf(java.util.UUID tenant) {
            return java.util.List.of();
        }

        @Override
        public void saveTenancy(com.uxplima.plots.domain.sale.Tenancy tenancy) {}
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a world this plugin does not run is never policed")
    void anotherWorldIsNeverPoliced() {
        assertThat(decide(survival, 3, 3).allowed())
                .describedAs("a survival world that started refusing block breaks because a plot plugin was"
                        + " installed is the worst kind of surprise")
                .isTrue();
    }

    @Test
    @DisplayName("a road belongs to nobody, and says so")
    void aRoadBelongsToNobody() {
        PlotAccess.Decision decision = decide(creative, 8, 8);

        assertThat(decision.reason()).isEqualTo(PlotAccess.Reason.ROAD);
        assertThat(decision.id()).isEmpty();
    }

    @Test
    @DisplayName("a road is open when the operator says so")
    void aRoadOpensWhenTheOperatorSaysSo() {
        protection = settings(true, false);

        assertThat(decide(creative, 8, 8).allowed()).isTrue();
    }

    @Test
    @DisplayName("an unclaimed plot is refused, and names the plot so a player can claim it")
    void anUnclaimedPlotIsRefused() {
        PlotAccess.Decision decision = decide(creative, 3, 3);

        assertThat(decision.reason()).isEqualTo(PlotAccess.Reason.UNCLAIMED);
        assertThat(decision.id()).contains(PlotId.of("creative", 0, 0));
        assertThat(decision.plot()).isEmpty();
    }

    @Test
    @DisplayName("an unclaimed plot opens when the operator says so")
    void anUnclaimedPlotOpensWhenTheOperatorSaysSo() {
        protection = settings(false, true);

        assertThat(decide(creative, 3, 3).allowed()).isTrue();
    }

    @Test
    @DisplayName("the owner may do everything on their own plot")
    void theOwnerMayEverything() {
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), player.getUniqueId(), NOW));

        for (TrustGrade grade : TrustGrade.values()) {
            assertThat(access.decide(player, at(creative, 3, 3), grade).allowed())
                    .describedAs(grade.key())
                    .isTrue();
        }
    }

    @Test
    @DisplayName("a member holds the grade they were given and nothing else")
    void amemberHoldsOnlyTheirGrade() {
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), UUID.randomUUID(), NOW)
                .withMember(player.getUniqueId(), Set.of(TrustGrade.BUILD)));

        assertThat(access.decide(player, at(creative, 3, 3), TrustGrade.BUILD).allowed())
                .isTrue();
        assertThat(access.decide(player, at(creative, 3, 3), TrustGrade.CONTAINER)
                        .reason())
                .isEqualTo(PlotAccess.Reason.NOT_TRUSTED);
    }

    @Test
    @DisplayName("a banned player is told they are banned rather than that they are not trusted")
    void abannedPlayerIsToldWhy() {
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), UUID.randomUUID(), NOW)
                .withMember(player.getUniqueId(), TrustGrade.ALL)
                .withBan(player.getUniqueId()));

        assertThat(decide(creative, 3, 3).reason()).isEqualTo(PlotAccess.Reason.BANNED);
    }

    @Test
    @DisplayName("the bypass works everywhere, including a road and a plot somebody else owns")
    void thebypassWorksEverywhere() {
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), UUID.randomUUID(), NOW));
        player.addAttachment(MockBukkit.createMockPlugin(), PlotAccess.BYPASS, true);

        assertThat(decide(creative, 3, 3).allowed()).isTrue();
        assertThat(decide(creative, 8, 8).allowed()).isTrue();
    }

    @Test
    @DisplayName("the answer carries the plot, so a refusal can name its owner")
    void theanswerCarriesThePlot() {
        UUID owner = UUID.randomUUID();
        plots.given(Plot.claimedBy(PlotId.of("creative", 0, 0), owner, NOW));

        assertThat(decide(creative, 3, 3).plot()).map(Plot::owner).contains(owner);
    }

    private PlotAccess.Decision decide(World world, int x, int z) {
        return access.decide(player, at(world, x, z), TrustGrade.BUILD);
    }

    private static Location at(World world, int x, int z) {
        return new Location(world, x, 64, z);
    }

    private static PluginSettings.Protection settings(boolean roads, boolean unclaimed) {
        return new PluginSettings.Protection(
                roads,
                unclaimed,
                Duration.ZERO,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                new PluginSettings.CrossBoundary(
                        true, true, true, true, true, true, true, true, true, true, true, true, true),
                new PluginSettings.Redstone(true, 200, Duration.ofSeconds(30L), List.of()),
                List.of());
    }

    /** The one plot world this test runs. */
    private static final class OneWorld implements PlotWorlds {

        @Override
        public java.util.Optional<PlotWorldSpec> find(String world) {
            return SPEC.world().equals(world) ? java.util.Optional.of(SPEC) : java.util.Optional.empty();
        }

        @Override
        public List<PlotWorldSpec> all() {
            return List.of(SPEC);
        }
    }

    /** Claimed plots in a map, which is all this rule reads. */
    private static final class TestRepository implements com.uxplima.plots.application.port.PlotRepository {

        private final java.util.Map<PlotId, Plot> rows = new java.util.LinkedHashMap<>();

        void given(Plot plot) {
            rows.put(plot.id(), plot);
        }

        @Override
        public java.util.Optional<Plot> find(PlotId id) {
            return java.util.Optional.ofNullable(rows.get(id));
        }

        @Override
        public java.util.List<com.uxplima.plots.domain.Plot> named(String name) {

            return java.util.List.of();
        }

        @Override
        public List<Plot> all() {
            return List.copyOf(rows.values());
        }

        @Override
        public List<Plot> ownedBy(UUID owner) {
            return List.of();
        }

        @Override
        public int countIn(UUID owner, String world) {
            return 0;
        }

        @Override
        public int countEverywhere(UUID owner) {
            return 0;
        }

        @Override
        public void save(Plot plot) {
            rows.put(plot.id(), plot);
        }

        @Override
        public void delete(PlotId id) {
            rows.remove(id);
        }
    }

    /**
     * No contest has ever been entered.
     *
     * <p>The freeze is a fourth question this class asks and not the subject of it, so the answer here is
     * always no: {@code ContestFreezeTest} is where the judging rule is proved.
     */
    private static final class NoEntries implements com.uxplima.plots.application.port.ContestEntryRepository {

        @Override
        public java.util.List<com.uxplima.plots.domain.contest.ContestEntry> of(String contest) {
            return java.util.List.of();
        }

        @Override
        public java.util.Optional<com.uxplima.plots.domain.contest.ContestEntry> entryOf(
                String contest, java.util.UUID player) {
            return java.util.Optional.empty();
        }

        @Override
        public java.util.Optional<com.uxplima.plots.domain.contest.ContestEntry> entryOn(PlotId plot) {
            return java.util.Optional.empty();
        }

        @Override
        public void save(com.uxplima.plots.domain.contest.ContestEntry entry) {
            throw new UnsupportedOperationException("nothing here enters a contest");
        }

        @Override
        public void remove(String contest, PlotId plot) {
            throw new UnsupportedOperationException("nothing here leaves a contest");
        }

        @Override
        public void forget(String contest) {
            throw new UnsupportedOperationException("nothing here ends a contest run");
        }
    }
}
