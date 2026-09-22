package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import com.uxplima.plots.adapter.inbound.ItemMeasure;
import com.uxplima.plots.adapter.inbound.PlotAccess;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.safety.ItemCheck;
import com.uxplima.plots.domain.safety.ItemLimits;
import com.uxplima.plots.domain.safety.ItemRule;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Stopping the items that take a server down before they reach anybody.
 *
 * <p>Five doors: putting one down, using one on a block or on an entity, moving one in an inventory, and
 * dropping one. That is not
 * every door there is and it is not meant to be. It is where an item stops being in somebody's hand and
 * starts being something everybody else has to render, which is where the damage happens.
 *
 * <p>Dropping was not one of them, and it is the plainest case of the sentence above: a dropped item is drawn
 * for everybody standing near it. And the inventory door read only the item already in the slot, while the
 * creative inventory, which every plot world hands out, puts a new item there from the cursor: a client could
 * write any item it liked into its own inventory and the check looked at what the slot held before.
 *
 * <p><b>The item is taken rather than the event refused.</b> Cancelling a click leaves the book in the
 * hotbar and the next click is the same event again, which on a busy server is the same check a hundred
 * times a second for ever. Taking it ends it, and the console says what was taken from whom so an operator
 * can ask.
 *
 * <p>Nothing is measured at all when the operator has turned every rule off, which is the cheapest this
 * can be: one boolean on the busiest event a creative server has.
 *
 * <p>The bypass node is the way past it, which staff already hold. There is no plot check here on purpose:
 * a crash book is not a thing somebody is allowed to do on their own plot, because the people it takes
 * down are standing outside it.
 */
@NullMarked
public final class CrashItemListener implements Listener {

    private final PlotLocations where;
    private final Messages messages;
    private final Effects effects;
    private final Supplier<ItemLimits> limits;
    private final Supplier<java.util.List<String>> refusal;
    private final Logger logger;

    public CrashItemListener(
            PlotLocations where,
            Messages messages,
            Effects effects,
            Supplier<ItemLimits> limits,
            Supplier<java.util.List<String>> refusal,
            Logger logger) {
        this.where = Objects.requireNonNull(where, "where");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.refusal = Objects.requireNonNull(refusal, "refusal");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Putting one down. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (take(event.getPlayer(), event.getItemInHand())) {
            event.setCancelled(true);
        }
    }

    /** Using one, which is how a book is opened and a firework is let off. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onUse(PlayerInteractEvent event) {
        ItemStack held = event.getItem();
        if (held != null && take(event.getPlayer(), held)) {
            event.setCancelled(true);
        }
    }

    /** Moving one about, which is how it is handed to somebody else. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player clicking)) {
            return;
        }
        ItemStack held = event.getCurrentItem();
        if (held != null && take(clicking, held)) {
            event.setCancelled(true);
            return;
        }
        // The item arriving, which in the creative inventory is one the client wrote itself.
        ItemStack arriving = event.getCursor();
        if (!arriving.getType().isAir() && take(clicking, arriving)) {
            event.setCancelled(true);
        }
    }

    /**
     * Using one on an entity, which is how an item goes into a frame or onto a stand.
     *
     * <p>A frame and a stand are where an item is put on show, drawn for everybody who walks past, and the use
     * door only saw blocks and air: a crash book hung on a wall was never looked at.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onUseOn(org.bukkit.event.player.PlayerInteractEntityEvent event) {
        ItemStack held = event.getPlayer().getInventory().getItem(event.getHand());
        if (!held.getType().isAir() && take(event.getPlayer(), held)) {
            event.setCancelled(true);
        }
    }

    /**
     * Dropping one, which puts it in front of everybody standing near.
     *
     * <p>The dropped item is removed rather than the drop refused. Refusing hands it straight back to the
     * inventory it came from, and the next drop is the same event again.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDrop(org.bukkit.event.player.PlayerDropItemEvent event) {
        org.bukkit.entity.Item dropped = event.getItemDrop();
        if (take(event.getPlayer(), dropped.getItemStack())) {
            dropped.remove();
        }
    }

    /**
     * Look at one item, and take it when it is one of ours.
     *
     * @return whether it was taken, so the caller can stop the event as well
     */
    private boolean take(Player holder, ItemStack stack) {
        ItemLimits how = limits.get();
        // Before anything is read off the stack. A server running none of this pays for one boolean on
        // the busiest event it has.
        if (!how.asksAnything() || stack.getType().isAir()) {
            return false;
        }
        if (holder.hasPermission(PlotAccess.BYPASS)) {
            return false;
        }
        org.bukkit.Location standing = holder.getLocation();
        if (standing == null || where.at(standing) instanceof PlotLocations.Where.NotAPlotWorld) {
            // This plugin polices its own worlds and nothing else. A survival world whose items started
            // disappearing because a plot plugin was installed would be the worst kind of surprise.
            return false;
        }
        Optional<ItemRule> broken = ItemCheck.against(ItemMeasure.of(stack, how), how);
        if (broken.isEmpty()) {
            return false;
        }
        org.bukkit.Material was = stack.getType();
        stack.setAmount(0);
        logger.warn(
                "event=crash_item_taken player={} rule={} item={}",
                holder.getName(),
                broken.get().id(),
                was);
        if (!effects.run(
                holder, refusal.get(), java.util.Map.of("rule", broken.get().id()))) {
            messages.send(
                    holder,
                    Keys.PLOT_ITEM_TAKEN,
                    Text.placeholder("rule", broken.get().id()));
        }
        return true;
    }
}
