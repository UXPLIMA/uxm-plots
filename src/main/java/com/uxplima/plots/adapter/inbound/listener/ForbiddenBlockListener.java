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

/**
 * The blocks nobody puts down, whoever owns the plot.
 *
 * <p>These are not griefing tools, they are the blocks that break a creative server rather than a build: a
 * command block runs whatever is written in it, a spawner fills the world, a barrier is an invisible wall
 * nobody can find afterwards, and a light block is the same problem with no way to see it at all.
 *
 * <p>The owner is refused too, because owning a plot is not the same as being trusted with the server. The
 * bypass is the way past it, which is the node a member of staff already holds.
 *
 * <p>The list is read on every place rather than held, so an operator who edits it and reloads sees the
 * change without a restart. It is a set lookup over a handful of names.
 */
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

    /** The list as names, folded so an operator may write it in any case. */
    private Set<String> names() {
        Set<String> folded = new java.util.LinkedHashSet<>();
        for (String written : forbidden.get()) {
            folded.add(written.trim().toUpperCase(Locale.ROOT));
        }
        return folded;
    }
}
