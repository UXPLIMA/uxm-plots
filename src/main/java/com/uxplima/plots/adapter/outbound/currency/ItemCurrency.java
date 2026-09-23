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

/**
 * Money that is an item in a pocket: diamonds, emeralds, whatever the operator named.
 *
 * <p>A server with no economy plugin still has this, which is what makes every shipped price work on a bare
 * install. It is also the currency a server with an economy plugin often wants anyway, because an item
 * changes hands in a way players understand.
 *
 * <p>It lives in the player, so it can only be read and written on the thread that owns them and only while
 * they are online. Both facts are told rather than worked around: {@link #paysOffline()} is false, and
 * every call here must arrive on that player's own lane. Whoever calls does the hopping, because only they
 * know what to do with the answer.
 *
 * <p>Whole numbers only. Half a diamond is not a thing, and a price of half a diamond is refused rather
 * than rounded: rounding takes money the plugin cannot give back.
 *
 * <p>Plain items only. A diamond renamed on an anvil, enchanted or given a model is not money: the inventory
 * will not hand one over when asked for a diamond, so a balance that counted it counted money nobody could
 * take. It did, and the take trusted the count, so renamed diamonds paid for anything and lost nothing.
 */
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

    /** Always. An item currency needs no plugin, which is the point of it. */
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
        // Counted before any of it is taken. Taking what is there and finding the rest missing leaves a
        // player short with nothing bought, which is the one outcome worse than a refusal.
        if (balanceOf(player).toWhole() < wanted) {
            return false;
        }
        int missing = online.getInventory().removeItem(new ItemStack(material, wanted)).values().stream()
                .mapToInt(ItemStack::getAmount)
                .sum();
        if (missing > 0) {
            // The pockets gave less than the count said they held. What was taken goes back, and the answer is
            // no: a take that reports yes on a part payment is a purchase somebody did not pay for.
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
        // What will not fit goes on the floor where they stand rather than vanishing. A payment that
        // silently ate itself because somebody's inventory was full is money nobody can account for.
        pockets.addItem(new ItemStack(material, amount.toWhole()))
                .values()
                .forEach(left -> online.getWorld().dropItemNaturally(online.getLocation(), left));
        return true;
    }
}
