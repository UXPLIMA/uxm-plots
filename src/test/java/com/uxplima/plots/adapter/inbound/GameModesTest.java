package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.world.ForcedGameMode;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.slf4j.LoggerFactory;

/**
 * A world may put everybody who walks into it into a game mode, and it never touches what they carry.
 *
 * <p>The inventory half is the part worth a test rather than a promise. Every plugin that has ever forced
 * a game mode has been asked to clear the inventory with it, and a half built inventory manager is how a
 * player loses what they were carrying with nothing to give it back.
 */
final class GameModesTest {

    private ServerMock server;
    private PlayerMock player;
    private GameModes modes;
    private final TwoWorlds worlds = new TwoWorlds();

    /** Two worlds: one that builds in creative and one that has no opinion at all. */
    private static final PlotWorldSpec CREATIVE = Worlds.forcing("creative", ForcedGameMode.Mode.CREATIVE);

    private static final PlotWorldSpec PLAIN = Worlds.of("plots");

    /** A game mode change spends nothing, so the money seam is a server with no economy declared. */
    private static com.uxplima.plots.application.port.Currencies noMonies() {
        return new com.uxplima.plots.application.port.Currencies() {

            @Override
            public java.util.Optional<com.uxplima.plots.application.port.Currency> find(
                    com.uxplima.plots.domain.CurrencyId id) {
                return java.util.Optional.empty();
            }

            @Override
            public java.util.Optional<com.uxplima.plots.application.port.Currency> preferred() {
                return java.util.Optional.empty();
            }
        };
    }

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        server.addSimpleWorld("creative");
        server.addSimpleWorld("plots");
        server.addSimpleWorld("lobby");
        server.setDefaultGameMode(GameMode.SURVIVAL);
        player = server.addPlayer();
        modes = new GameModes(
                worlds,
                server,
                new Effects(
                        LoggerFactory.getLogger(GameModesTest.class),
                        server,
                        new com.uxplima.plots.testing.DirectScheduler(),
                        GameModesTest::noMonies),
                new com.uxplima.uxmlib.text.message.Messages(
                        com.uxplima.uxmlib.text.message.MessageCatalogLoader.fromNodes(
                                java.util.Map.of(), java.util.Locale.ENGLISH),
                        com.uxplima.uxmlib.text.message.LocaleSource.ofDefault(java.util.Locale.ENGLISH)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("somebody who walks into a forcing world is put into its mode")
    void itputsThemIn() {
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(server.getWorld("creative").getSpawnLocation());

        modes.arrived(player, "lobby");

        assertThat(player.getGameMode()).isEqualTo(GameMode.CREATIVE);
    }

    @Test
    @DisplayName("nothing they carry is touched, and that is the whole of what this plugin does not do")
    void ittouchesNoInventory() {
        player.setGameMode(GameMode.SURVIVAL);
        player.getInventory().addItem(new ItemStack(Material.DIAMOND, 7));
        player.teleport(server.getWorld("creative").getSpawnLocation());

        modes.arrived(player, "lobby");

        assertThat(player.getInventory().contains(Material.DIAMOND, 7))
                .describedAs("splitting an inventory per world is its own product, and a half built one"
                        + " loses what somebody was carrying with nothing to give it back")
                .isTrue();
    }

    @Test
    @DisplayName("walking out of a forcing world puts them on the server's own default")
    void itputsThemBack() {
        player.setGameMode(GameMode.CREATIVE);
        player.teleport(server.getWorld("lobby").getSpawnLocation());

        modes.arrived(player, "creative");

        assertThat(player.getGameMode()).isEqualTo(GameMode.SURVIVAL);
    }

    @Test
    @DisplayName("walking between two worlds that say nothing leaves them alone")
    void itleavesOrdinaryWorldsAlone() {
        player.setGameMode(GameMode.CREATIVE);
        player.teleport(server.getWorld("lobby").getSpawnLocation());

        modes.arrived(player, "plots");

        assertThat(player.getGameMode())
                .describedAs("a world that never had an opinion about somebody's mode does not get one"
                        + " when they leave it")
                .isEqualTo(GameMode.CREATIVE);
    }

    @Test
    @DisplayName("somebody who is excused keeps what they set themselves")
    void itexcusesWhoeverHoldsTheNode() {
        player.addAttachment(MockBukkit.createMockPlugin(), GameModes.KEEP, true);
        player.setGameMode(GameMode.SPECTATOR);
        player.teleport(server.getWorld("creative").getSpawnLocation());

        modes.arrived(player, "lobby");

        assertThat(player.getGameMode()).isEqualTo(GameMode.SPECTATOR);
    }

    @Test
    @DisplayName("joining straight into a forcing world works, even with nowhere to have come from")
    void itworksOnAJoin() {
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(server.getWorld("creative").getSpawnLocation());

        modes.arrived(player, null);

        assertThat(player.getGameMode()).isEqualTo(GameMode.CREATIVE);
    }

    @Test
    @DisplayName("a world that stops forcing while somebody is in it still lets them out of its mode")
    void aReloadDoesNotStrandThem() {
        // The operator turns creative off in the world file and reloads while a player stands in it in the
        // creative the world gave them. Walking out used to ask the world as it is now, which says nothing,
        // so the player carried creative into every survival world on the server.
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(server.getWorld("creative").getSpawnLocation());
        modes.arrived(player, "lobby");
        worlds.creativeForces = false;

        player.teleport(server.getWorld("lobby").getSpawnLocation());
        modes.arrived(player, "creative");

        assertThat(player.getGameMode())
                .describedAs("the mode this plugin put them in is the mode it takes back, whatever the file says now")
                .isEqualTo(GameMode.SURVIVAL);
    }

    @Test
    @DisplayName("a mode somebody else set in between is theirs, and leaving does not undo it")
    void aModeSetSinceIsKept() {
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(server.getWorld("creative").getSpawnLocation());
        modes.arrived(player, "lobby");
        player.setGameMode(GameMode.ADVENTURE);

        player.teleport(server.getWorld("lobby").getSpawnLocation());
        modes.arrived(player, "creative");

        assertThat(player.getGameMode())
                .describedAs("staff put them in adventure after the world put them in creative. The world's"
                        + " mode is gone, and the one they are in now is not this plugin's to change")
                .isEqualTo(GameMode.ADVENTURE);
    }

    @Test
    @DisplayName("joining into an ordinary world with a forced mode still on them takes it back")
    void aJoinTakesItBack() {
        // Logged out in the creative world, and the world stopped forcing before they came back. The server
        // kept their creative, and nowhere to have come from is no reason to keep it.
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(server.getWorld("creative").getSpawnLocation());
        modes.arrived(player, "lobby");
        worlds.creativeForces = false;

        modes.arrived(player, null);

        assertThat(player.getGameMode()).isEqualTo(GameMode.SURVIVAL);
    }

    @Test
    @DisplayName("the doctor names the worlds that have an opinion")
    void thedoctorNamesThem() {
        assertThat(modes.anyForcing())
                .hasValueSatisfying(said -> assertThat(said)
                        .describedAs("it is the setting an operator forgets they wrote, so it says the world and"
                                + " the mode rather than a count")
                        .contains("creative is creative"));
    }

    /** The two worlds this test runs on, which is all a plot world reader has to answer. */
    private static final class TwoWorlds implements PlotWorlds {

        /** Whether the creative world still forces, which a reload of its file can change under a player. */
        private boolean creativeForces = true;

        @Override
        public Optional<PlotWorldSpec> find(String world) {
            if (CREATIVE.world().equals(world)) {
                return Optional.of(creativeForces ? CREATIVE : Worlds.of("creative"));
            }
            return PLAIN.world().equals(world) ? Optional.of(PLAIN) : Optional.empty();
        }

        @Override
        public List<PlotWorldSpec> all() {
            return List.of(creativeForces ? CREATIVE : Worlds.of("creative"), PLAIN);
        }
    }
}
