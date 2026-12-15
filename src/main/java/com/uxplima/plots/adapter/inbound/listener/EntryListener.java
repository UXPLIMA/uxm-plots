package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class EntryListener implements Listener {

    @FunctionalInterface
    public interface MayBuild {

        boolean here(Player player, Location at);
    }

    private final PlotFlagLookup flags;
    private final MayBuild mayBuild;

    public EntryListener(PlotFlagLookup flags, MayBuild mayBuild) {
        this.flags = Objects.requireNonNull(flags, "flags");
        this.mayBuild = Objects.requireNonNull(mayBuild, "mayBuild");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (stoppedAtTheWall(event.getPlayer(), event.getFrom(), event.getTo())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (stoppedAtTheWall(event.getPlayer(), event.getFrom(), event.getTo())) {
            event.setCancelled(true);
        }
    }

    private boolean stoppedAtTheWall(Player player, Location from, @Nullable Location to) {
        if (to == null
                || (from.getBlockX() == to.getBlockX()
                        && from.getBlockZ() == to.getBlockZ()
                        && from.getBlockY() == to.getBlockY())) {
            return false;
        }
        Plot going = flags.plotAt(to).orElse(null);
        if (going == null
                || flags.plotAt(from).map(plot -> plot.id().equals(going.id())).orElse(false)) {
            return false;
        }
        if (mayBuild.here(player, to)) {
            return false;
        }
        return !flags.isOn(to, PlotFlag.ENTRY) || !going.admits(player.getUniqueId());
    }
}
