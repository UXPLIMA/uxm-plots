package com.uxplima.plots.adapter.outbound.currency;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.Nullable;

public final class ItemCurrency implements Currency {

    private final CurrencyId id;
    private final Material material;
    private final Server server;

    public ItemCurrency(CurrencyId id, Material material, Server server) {
        this.id = Objects.requireNonNull(id, "id");
        this.material = Objects.requireNonNull(material, "material");
        this.server = Objects.requireNonNull(server, "server");
    }

    @Override
    public CurrencyId id() {
        return id;
    }

    @Override
    public boolean isReady() {
        return true;
    }

    @Override
    public boolean paysOffline() {
        return false;
    }

    @Override
    public boolean isWhole() {
        return true;
    }

    @Override
    public Money balanceOf(UUID player) {
        Objects.requireNonNull(player, "player");
        @Nullable Player online = server.getPlayer(player);
        if (online == null) {
            return Money.zero(id);
        }
        ItemStack plain = new ItemStack(material);
        int held = 0;
        for (ItemStack stack : online.getInventory().getStorageContents()) {
            if (stack != null && stack.isSimilar(plain)) {
                held += stack.getAmount();
            }
        }
        return new Money(id, BigDecimal.valueOf(held));
    }

    @Override
    public boolean take(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        @Nullable Player online = server.getPlayer(player);
        if (online == null || !amount.isWhole()) {
            return false;
        }
        int wanted = amount.toWhole();
        if (balanceOf(player).toWhole() < wanted) {
            return false;
        }
        int missing = online.getInventory().removeItem(new ItemStack(material, wanted)).values().stream()
                .mapToInt(ItemStack::getAmount)
                .sum();
        if (missing > 0) {
            give(player, new Money(id, BigDecimal.valueOf((long) wanted - missing)));
            return false;
        }
        return true;
    }

    @Override
    public boolean give(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        @Nullable Player online = server.getPlayer(player);
        if (online == null || !amount.isWhole()) {
            return false;
        }
        PlayerInventory pockets = online.getInventory();
        pockets.addItem(new ItemStack(material, amount.toWhole()))
                .values()
                .forEach(left -> online.getWorld().dropItemNaturally(online.getLocation(), left));
        return true;
    }
}
