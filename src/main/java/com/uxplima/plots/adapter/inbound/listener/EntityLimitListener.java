package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;

import com.uxplima.plots.adapter.inbound.PlotEntities;
import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.inbound.Refusals;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.EntityLimits;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.Nullable;

public final class EntityLimitListener implements Listener {

    private final PlotLocations where;
    private final PlotFlagLookup lookup;
    private final Refusals refusals;

    private final java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf;

    public EntityLimitListener(PlotLocations where, PlotFlagLookup lookup, Refusals refusals) {
        this(where, lookup, refusals, java.util.Set::of);
    }

    public EntityLimitListener(
            PlotLocations where,
            PlotFlagLookup lookup,
            Refusals refusals,
            java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf) {
        this.squaresOf = Objects.requireNonNull(squaresOf, "squaresOf");
        this.where = Objects.requireNonNull(where, "where");
        this.lookup = Objects.requireNonNull(lookup, "lookup");
        this.refusals = Objects.requireNonNull(refusals, "refusals");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (isFull(event.getLocation(), event.getEntityType())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(EntityPlaceEvent event) {
        if (!isFull(event.getEntity().getLocation(), event.getEntity().getType())) {
            return;
        }
        event.setCancelled(true);
        tell(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onVehicle(org.bukkit.event.vehicle.VehicleCreateEvent event) {
        Entity vehicle = event.getVehicle();
        if (isFull(vehicle.getLocation(), vehicle.getType())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEgg(org.bukkit.event.player.PlayerInteractEvent event) {
        org.bukkit.inventory.ItemStack held = event.getItem();
        org.bukkit.block.Block clicked = event.getClickedBlock();
        if (event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK || held == null || clicked == null) {
            return;
        }
        Optional<EntityType> hatching = hatchedBy(held.getType());
        if (hatching.isEmpty()) {
            return;
        }
        Location at = clicked.getRelative(event.getBlockFace()).getLocation();
        if (isFull(at, hatching.get())) {
            event.setCancelled(true);
            tell(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreed(org.bukkit.event.entity.EntityBreedEvent event) {
        Entity child = event.getEntity();
        if (isFull(child.getLocation(), child.getType())) {
            event.setCancelled(true);
            tell(event.getBreeder() instanceof Player breeder ? breeder : null);
        }
    }

    static Optional<EntityType> hatchedBy(org.bukkit.Material item) {
        String name = item.name();
        if (!name.endsWith("_SPAWN_EGG")) {
            return Optional.empty();
        }
        String mob = name.substring(0, name.length() - "_SPAWN_EGG".length());
        for (EntityType type : EntityType.values()) {
            if (type.name().equals(mob)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        Entity hanging = event.getEntity();
        if (!isFull(hanging.getLocation(), hanging.getType())) {
            return;
        }
        event.setCancelled(true);
        tell(event.getPlayer());
    }

    private void tell(@Nullable Player player) {
        if (player != null) {
            refusals.sayPlotIsFull(player);
        }
    }

    private boolean isFull(Location at, EntityType type) {
        Optional<PlotWorldSpec> world = lookup.worldAt(at);
        if (world.isEmpty()) {
            return false;
        }
        EntityLimits limits = world.get().entities();
        if (!limits.limitsAnything()) {
            return false;
        }
        Optional<Build> build = buildAt(at, world.get());
        if (build.isEmpty()) {
            return false;
        }
        @Nullable World in = at.getWorld();
        if (in == null) {
            return false;
        }
        int perType = limits.forType(type.name());
        if (perType > 0
                && build.get().count(piece -> PlotEntities.countOfType(in, piece, type))
                        >= perType * build.get().plots()) {
            return true;
        }
        return limits.total() > 0
                && build.get().count(piece -> PlotEntities.countAll(in, piece))
                        >= limits.total() * build.get().plots();
    }

    private record Build(java.util.List<PlotBounds> pieces, int plots) {

        int count(java.util.function.ToIntFunction<PlotBounds> onePiece) {
            int total = 0;
            for (PlotBounds piece : pieces) {
                total += onePiece.applyAsInt(piece);
            }
            return total;
        }
    }

    private Optional<Build> buildAt(Location at, PlotWorldSpec world) {
        return where.plotAt(at).map(plot -> {
            java.util.Set<PlotId> squares = squaresOf.apply(plot);
            return new Build(
                    world.grid()
                            .piecesOf(squares.stream().map(PlotId::coordinates).toList()),
                    squares.size());
        });
    }
}
