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

/**
 * How many entities a plot may hold.
 *
 * <p>Nobody builds a lag machine out of blocks. They build it out of four hundred minecarts, and the server
 * dies quietly a week later with nothing in the log to say which plot did it. This is the layer that stops
 * that, and it is the one every product in this market either leaves out or adds after the first outage.
 *
 * <p>The count is taken only when something is about to appear, which is rare, and never on a tick. A world
 * that limits nothing skips the count entirely, so a server that does not want this pays nothing for it.
 *
 * <p>A player who caused it is told. A mob that appeared on its own is not, because there is nobody to tell
 * and a plot full of cows is the owner's business.
 */
public final class EntityLimitListener implements Listener {

    private final PlotLocations where;
    private final PlotFlagLookup lookup;
    private final Refusals refusals;

    /**
     * Every plot of the build a plot belongs to.
     *
     * <p>A merged build was counted by the square an entity stood on, against a cap for one plot: every square
     * of it had the whole cap, and what stood on the roads the merge opened was counted against none. It is
     * counted over the whole build now, against the cap once for every plot of land it holds, so merging
     * neither buys room nor takes it away.
     */
    private final java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf;

    /** Limits on a server with no merges, which is every test that is not about one. */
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

    /** A boat, a minecart, an armour stand or an end crystal: everything a player puts down by hand. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(EntityPlaceEvent event) {
        if (!isFull(event.getEntity().getLocation(), event.getEntity().getType())) {
            return;
        }
        event.setCancelled(true);
        tell(event.getPlayer());
    }

    /**
     * A minecart or a boat, however it arrived.
     *
     * <p>A player putting one down is the event above, and a dispenser putting one down is not: it is not a
     * player and a minecart is not a creature, so neither door counted it. The four hundred minecarts this
     * class exists for are laid by a dispenser on a clock, and they went through unseen. Nobody is told,
     * because nobody placed it.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onVehicle(org.bukkit.event.vehicle.VehicleCreateEvent event) {
        Entity vehicle = event.getVehicle();
        if (isFull(vehicle.getLocation(), vehicle.getType())) {
            event.setCancelled(true);
        }
    }

    /**
     * A spawn egg, asked about before it is used so the player who used it can be told.
     *
     * <p>The mob an egg makes arrives as a spawn with no player on it, so the full plot refused it in silence:
     * the egg did nothing and nobody said why, which requirement eighteen asks the opposite of.
     */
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

    /**
     * Two animals bred, asked about with the player who fed them, so that player is told.
     *
     * <p>The same silence as the egg: the calf arrives as a spawn that names nobody.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreed(org.bukkit.event.entity.EntityBreedEvent event) {
        Entity child = event.getEntity();
        if (isFull(child.getLocation(), child.getType())) {
            event.setCancelled(true);
            tell(event.getBreeder() instanceof Player breeder ? breeder : null);
        }
    }

    /** The mob a spawn egg makes, read off its name, or nothing for anything that is not an egg. */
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

    /** A painting or an item frame, which arrives as its own event. */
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

    /**
     * Whether one more of this kind would be one too many.
     *
     * <p>Two questions in one: the cap for this kind, and the ceiling over everything. Both are asked only
     * when the world sets one, and the per type count is taken first because it is the one an operator
     * usually sets and the one that usually answers.
     */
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

    /** Every piece of ground a build covers, and how many plots of land it holds. */
    private record Build(java.util.List<PlotBounds> pieces, int plots) {

        /** A count taken over every piece and added up. */
        int count(java.util.function.ToIntFunction<PlotBounds> onePiece) {
            int total = 0;
            for (PlotBounds piece : pieces) {
                total += onePiece.applyAsInt(piece);
            }
            return total;
        }
    }

    /**
     * The build this place is part of, or empty when it is a road.
     *
     * <p>A road is not limited. Nothing is meant to stand there anyway, and an entity that wandered onto one
     * belongs to whoever let it out rather than to the road.
     */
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
