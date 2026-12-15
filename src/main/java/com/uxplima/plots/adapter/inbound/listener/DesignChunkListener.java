package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;

import com.uxplima.plots.adapter.outbound.world.DesignDetailsPaster;
import com.uxplima.plots.application.port.PlotWorlds;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class DesignChunkListener implements Listener {

    private final PlotWorlds worlds;
    private final DesignDetailsPaster details;

    public DesignChunkListener(PlotWorlds worlds, DesignDetailsPaster details) {
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.details = Objects.requireNonNull(details, "details");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(ChunkLoadEvent event) {
        if (!event.isNewChunk()) {
            return;
        }
        worlds.find(event.getWorld().getName())
                .filter(spec -> !spec.design().isEmpty())
                .ifPresent(spec -> details.intoChunk(
                        event.getWorld(),
                        spec,
                        event.getChunk().getX(),
                        event.getChunk().getZ()));
    }
}
