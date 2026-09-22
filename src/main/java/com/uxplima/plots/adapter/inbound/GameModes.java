package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.GameMode;
import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.world.ForcedGameMode;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Putting people into the game mode their world asks for.
 *
 * <p>A creative plot world beside a survival lobby is the ordinary shape of this market, and an operator
 * who runs one should not need a second plugin to make the two behave.
 *
 * <p><b>Nothing here touches an inventory, ever.</b> Splitting an inventory per world is its own product
 * and a half built one loses items: somebody who logs out in the wrong world with the wrong inventory
 * loaded has lost what they were carrying and nothing gives it back. A creative world that hands out blocks
 * is a thing every operator already knows how to answer. Half an inventory manager is a support thread.
 *
 * <p><b>Nothing is remembered.</b> Which mode somebody should be in is worked out from the world they are
 * in and the world they came from, both of which the server already knows. A plugin that wrote down what
 * everybody used to be would be a plugin with a list that is wrong after a crash, wrong after a rank
 * change, and wrong for the player who was put into creative by somebody else in between.
 *
 * <p>So leaving a forcing world puts somebody on the server's own default mode, and only when the world
 * they left was forcing one. Somebody walking between two ordinary worlds is not touched, and neither is
 * anybody holding the excusing permission: staff keep whatever they set themselves.
 *
 * <p><b>The plugin still keeps no list, and the player now carries one line.</b> Whether the world they
 * left was forcing was asked of the world as its file stands now. An operator who turned creative off and
 * reloaded while somebody stood in that world in creative left them in creative for good: every world they
 * walked into said nothing, so nothing took it back. The mode this plugin set is written on the player
 * instead, in their own saved data, which a crash, a restart and a reload all leave where it is. Leaving
 * takes it back only while they are still in it, so a mode somebody else set in between stays theirs.
 */
@NullMarked
public final class GameModes {

    /** What excuses somebody. Staff hold it, and they keep whatever mode they set themselves. */
    public static final String KEEP = "uxmplots.gamemode.keep";

    /** The line on the player that says which mode this plugin put them in. */
    private static final org.bukkit.NamespacedKey FORCED = new org.bukkit.NamespacedKey("uxmplots", "forced-game-mode");

    private final PlotWorlds worlds;
    private final Server server;
    private final Effects effects;
    private final Messages messages;

    public GameModes(PlotWorlds worlds, Server server, Effects effects, Messages messages) {
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.server = Objects.requireNonNull(server, "server");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    /**
     * Put somebody into the mode the world they are now in asks for.
     *
     * <p>Called on the region ticking them, which is where a game mode may be set. {@code cameFrom} is the
     * world they just left, or nothing when they have only just logged in.
     */
    public void arrived(Player player, @Nullable String cameFrom) {
        Objects.requireNonNull(player, "player");
        if (player.hasPermission(KEEP)) {
            return;
        }
        ForcedGameMode here = asks(player.getWorld().getName());
        if (here.forces()) {
            GameMode mode = modeOf(here.mode());
            put(player, mode, here.onEntering(), Keys.WORLD_GAME_MODE_SET);
            player.getPersistentDataContainer()
                    .set(FORCED, org.bukkit.persistence.PersistentDataType.STRING, mode.name());
            return;
        }
        String marked =
                player.getPersistentDataContainer().get(FORCED, org.bukkit.persistence.PersistentDataType.STRING);
        if (marked != null) {
            player.getPersistentDataContainer().remove(FORCED);
            if (player.getGameMode().name().equals(marked)) {
                put(player, server.getDefaultGameMode(), here.onLeaving(), Keys.WORLD_GAME_MODE_RESTORED);
            }
            // Otherwise somebody put them in another mode since, and that one is theirs.
            return;
        }
        if (cameFrom == null || !asks(cameFrom).forces()) {
            // An ordinary world they were not put into anything for. Nobody's mode is this plugin's to
            // change on the way out of a world that never had an opinion about it.
            return;
        }
        // A player put into the mode before the line on them was written, which only the file can answer for.
        put(player, server.getDefaultGameMode(), here.onLeaving(), Keys.WORLD_GAME_MODE_RESTORED);
    }

    /** What a world asks for, or nothing at all when it is not a plot world. */
    private ForcedGameMode asks(String world) {
        return worlds.find(world).map(PlotWorldSpec::gameMode).orElse(ForcedGameMode.NONE);
    }

    /**
     * Set the mode and say so.
     *
     * <p>The effect list runs when the operator wrote one, and the shipped line runs when they did not, so
     * a server that wants a sound writes a sound and a server that wants nothing writes an empty list.
     */
    private void put(Player player, GameMode mode, List<String> written, Keys said) {
        if (player.getGameMode() == mode) {
            // Already in it. Saying so again on every world change would be a line somebody reads twice
            // walking through a door.
            return;
        }
        player.setGameMode(mode);
        if (!effects.run(player, written)) {
            messages.send(player, said, Text.placeholder("mode", mode.name().toLowerCase(Locale.ROOT)));
        }
    }

    /** The server's word for the mode a world file names. */
    private static GameMode modeOf(ForcedGameMode.Mode mode) {
        return switch (mode) {
            case SURVIVAL -> GameMode.SURVIVAL;
            case CREATIVE -> GameMode.CREATIVE;
            case ADVENTURE -> GameMode.ADVENTURE;
            case SPECTATOR -> GameMode.SPECTATOR;
            // Never reached: a world that forces nothing never gets here, and the caller is the only
            // caller. Answered rather than thrown, because a throw on a join is a player who cannot log in.
            case NONE -> GameMode.SURVIVAL;
        };
    }

    /** Whether any world at all has an opinion, which is what the doctor reports. */
    public Optional<String> anyForcing() {
        return worlds.all().stream()
                .filter(world -> world.gameMode().forces())
                .map(world -> world.world() + " is " + world.gameMode().mode().id())
                .reduce((one, two) -> one + ", " + two);
    }
}
