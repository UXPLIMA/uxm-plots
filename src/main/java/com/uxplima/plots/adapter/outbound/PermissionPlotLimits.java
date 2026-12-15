package com.uxplima.plots.adapter.outbound;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachmentInfo;

import com.uxplima.plots.application.port.PlotLimits;
import com.uxplima.plots.application.port.PlotWorlds;

public final class PermissionPlotLimits implements PlotLimits {

    private static final String UNLIMITED = "unlimited";

    private static final int NO_LIMIT = 0;

    private final Server server;
    private final PlotWorlds worlds;
    private final Supplier<PluginSettings.Limits> settings;
    private final java.util.function.ToIntFunction<UUID> earned;
    private final java.util.function.ToIntFunction<UUID> bought;

    public PermissionPlotLimits(
            Server server,
            PlotWorlds worlds,
            Supplier<PluginSettings.Limits> settings,
            java.util.function.ToIntFunction<UUID> earned,
            java.util.function.ToIntFunction<UUID> bought) {
        this.server = Objects.requireNonNull(server, "server");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.earned = Objects.requireNonNull(earned, "earned");
        this.bought = Objects.requireNonNull(bought, "bought");
    }

    @Override
    public int inWorld(UUID player, String world) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(world, "world");
        int fromWorld = worlds.find(world)
                .map(com.uxplima.plots.domain.world.PlotWorldSpec::maxPlotsPerPlayer)
                .orElse(NO_LIMIT);
        return highest(player, settings.get().worldNode(), fromWorld);
    }

    @Override
    public int everywhere(UUID player) {
        Objects.requireNonNull(player, "player");
        int fromNode =
                highest(player, settings.get().totalNode(), settings.get().defaultTotal());
        return fromNode <= NO_LIMIT ? fromNode : fromNode + earned.applyAsInt(player) + bought.applyAsInt(player);
    }

    private int highest(UUID id, String prefix, int fallback) {
        Player player = server.getPlayer(id);
        if (player == null || prefix.isBlank()) {
            return fallback;
        }
        String node = prefix.endsWith(".") ? prefix : prefix + ".";
        int best = Integer.MIN_VALUE;
        for (PermissionAttachmentInfo held : player.getEffectivePermissions()) {
            if (!held.getValue() || !held.getPermission().startsWith(node)) {
                continue;
            }
            String suffix = held.getPermission().substring(node.length());
            if (UNLIMITED.equals(suffix.toLowerCase(Locale.ROOT))) {
                return NO_LIMIT;
            }
            try {
                best = Math.max(best, Integer.parseInt(suffix));
            } catch (NumberFormatException notARung) {
                // ignored
            }
        }
        return best == Integer.MIN_VALUE ? fallback : Math.max(best, 0);
    }
}
