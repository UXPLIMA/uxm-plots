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

@NullMarked
public final class GameModes {

    public static final String KEEP = "uxmplots.gamemode.keep";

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
            return;
        }
        if (cameFrom == null || !asks(cameFrom).forces()) {
            return;
        }
        put(player, server.getDefaultGameMode(), here.onLeaving(), Keys.WORLD_GAME_MODE_RESTORED);
    }

    private ForcedGameMode asks(String world) {
        return worlds.find(world).map(PlotWorldSpec::gameMode).orElse(ForcedGameMode.NONE);
    }

    private void put(Player player, GameMode mode, List<String> written, Keys said) {
        if (player.getGameMode() == mode) {
            return;
        }
        player.setGameMode(mode);
        if (!effects.run(player, written)) {
            messages.send(player, said, Text.placeholder("mode", mode.name().toLowerCase(Locale.ROOT)));
        }
    }

    private static GameMode modeOf(ForcedGameMode.Mode mode) {
        return switch (mode) {
            case SURVIVAL -> GameMode.SURVIVAL;
            case CREATIVE -> GameMode.CREATIVE;
            case ADVENTURE -> GameMode.ADVENTURE;
            case SPECTATOR -> GameMode.SPECTATOR;
            case NONE -> GameMode.SURVIVAL;
        };
    }

    public Optional<String> anyForcing() {
        return worlds.all().stream()
                .filter(world -> world.gameMode().forces())
                .map(world -> world.world() + " is " + world.gameMode().mode().id())
                .reduce((one, two) -> one + ", " + two);
    }
}
