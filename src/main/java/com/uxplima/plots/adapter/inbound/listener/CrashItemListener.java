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

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (take(event.getPlayer(), event.getItemInHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onUse(PlayerInteractEvent event) {
        ItemStack held = event.getItem();
        if (held != null && take(event.getPlayer(), held)) {
            event.setCancelled(true);
        }
    }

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
        ItemStack arriving = event.getCursor();
        if (!arriving.getType().isAir() && take(clicking, arriving)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onUseOn(org.bukkit.event.player.PlayerInteractEntityEvent event) {
        ItemStack held = event.getPlayer().getInventory().getItem(event.getHand());
        if (!held.getType().isAir() && take(event.getPlayer(), held)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDrop(org.bukkit.event.player.PlayerDropItemEvent event) {
        org.bukkit.entity.Item dropped = event.getItemDrop();
        if (take(event.getPlayer(), dropped.getItemStack())) {
            dropped.remove();
        }
    }

    private boolean take(Player holder, ItemStack stack) {
        ItemLimits how = limits.get();
        if (!how.asksAnything() || stack.getType().isAir()) {
            return false;
        }
        if (holder.hasPermission(PlotAccess.BYPASS)) {
            return false;
        }
        org.bukkit.Location standing = holder.getLocation();
        if (standing == null || where.at(standing) instanceof PlotLocations.Where.NotAPlotWorld) {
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
