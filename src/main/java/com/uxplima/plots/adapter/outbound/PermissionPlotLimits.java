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

/**
 * How many plots a player may hold, read off whichever numbered node they happen to hold.
 *
 * <p>This plugin knows no rank name and never will. The operator names a prefix in {@code config.conf} and
 * then grants {@code <prefix>.12} to whichever group they like; this reads the number off the end. The
 * highest number a player holds wins, and they do not add up, because a player who holds three rungs
 * expects the best one rather than arithmetic nobody can predict.
 *
 * <p>{@code <prefix>.unlimited} is the one word that is not a number, and it means what it says.
 *
 * <p>A player who holds no rung at all falls back to the default: the world's own
 * {@code max-plots-per-player} for a world, and {@code config.conf} for the total. So an operator who wants
 * one number for everybody writes it in one place and grants nothing.
 */
public final class PermissionPlotLimits implements PlotLimits {

    /** The suffix that means no limit, spelled out rather than written as a number. */
    private static final String UNLIMITED = "unlimited";

    /** What this returns when nothing limits the player. */
    private static final int NO_LIMIT = 0;

    private final Server server;
    private final PlotWorlds worlds;
    private final Supplier<PluginSettings.Limits> settings;

    public PermissionPlotLimits(Server server, PlotWorlds worlds, Supplier<PluginSettings.Limits> settings) {
        this.server = Objects.requireNonNull(server, "server");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.settings = Objects.requireNonNull(settings, "settings");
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
        return highest(player, settings.get().totalNode(), settings.get().defaultTotal());
    }

    /**
     * The best rung the player holds under {@code prefix}, or {@code fallback} when they hold none.
     *
     * <p>An offline player holds nothing we can read, so they get the fallback. Every call site here is a
     * player who is standing on the plot they are asking about, so that case is the reload window and not a
     * feature.
     */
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
                // A node under this prefix that is not a number is somebody else's node, or a typo. Either
                // way it is not this plugin's business to complain about what an operator granted.
            }
        }
        return best == Integer.MIN_VALUE ? fallback : Math.max(best, 0);
    }
}
