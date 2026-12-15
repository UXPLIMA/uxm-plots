package com.uxplima.plots.adapter.inbound.listener;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

import com.uxplima.plots.adapter.inbound.PlotAccess;
import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.Refusals;

public final class ForbiddenBlockListener implements Listener {

    private final PlotFlagLookup lookup;
    private final Refusals refusals;
    private final Supplier<java.util.List<String>> forbidden;

    public ForbiddenBlockListener(
            PlotFlagLookup lookup, Refusals refusals, Supplier<java.util.List<String>> forbidden) {
        this.lookup = Objects.requireNonNull(lookup, "lookup");
        this.refusals = Objects.requireNonNull(refusals, "refusals");
        this.forbidden = Objects.requireNonNull(forbidden, "forbidden");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission(PlotAccess.BYPASS)) {
            return;
        }
        if (lookup.worldAt(event.getBlockPlaced().getLocation()).isEmpty()) {
            return;
        }
        Material placed = event.getBlockPlaced().getType();
        if (!names().contains(placed.name())) {
            return;
        }
        event.setCancelled(true);
        refusals.sayBlockIsForbidden(player, placed.name());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityPlace(org.bukkit.event.entity.EntityPlaceEvent event) {
        @org.jspecify.annotations.Nullable Player player = event.getPlayer();
        if (player != null && player.hasPermission(PlotAccess.BYPASS)) {
            return;
        }
        if (!forbiddenHere(event.getEntity())) {
            return;
        }
        event.setCancelled(true);
        if (player != null) {
            refusals.sayBlockIsForbidden(player, event.getEntity().getType().name());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onVehicle(org.bukkit.event.vehicle.VehicleCreateEvent event) {
        if (forbiddenHere(event.getVehicle())) {
            event.setCancelled(true);
        }
    }

    private boolean forbiddenHere(org.bukkit.entity.Entity entity) {
        return lookup.worldAt(entity.getLocation()).isPresent()
                && names().contains(entity.getType().name());
    }

    private Set<String> names() {
        Set<String> folded = new java.util.LinkedHashSet<>();
        for (String written : forbidden.get()) {
            folded.add(written.trim().toUpperCase(Locale.ROOT));
        }
        return folded;
    }
}
