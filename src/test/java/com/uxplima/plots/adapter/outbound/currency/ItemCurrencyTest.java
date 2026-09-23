package com.uxplima.plots.adapter.outbound.currency;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import net.kyori.adventure.text.Component;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/**
 * Items as money: what is counted is what can be taken, and a take either takes all of it or none.
 *
 * <p>The balance counted every diamond, a renamed one included, while the take asked the inventory for plain
 * diamonds and never read what it could not find. A player holding diamonds renamed on an anvil showed a balance,
 * paid nothing, and was told they had paid: a plot, a slot or a place in the gallery for free.
 */
final class ItemCurrencyTest {

    private static final CurrencyId DIAMONDS = new CurrencyId("diamonds");

    private ServerMock server;
    private PlayerMock player;
    private ItemCurrency diamonds;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        diamonds = new ItemCurrency(DIAMONDS, Material.DIAMOND, server);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("plain diamonds are counted, taken and given")
    void plainDiamonds() {
        player.getInventory().addItem(new ItemStack(Material.DIAMOND, 10));

        assertThat(diamonds.balanceOf(player.getUniqueId())).isEqualTo(money(10));
        assertThat(diamonds.take(player.getUniqueId(), money(4))).isTrue();
        assertThat(diamonds.balanceOf(player.getUniqueId())).isEqualTo(money(6));
        assertThat(diamonds.give(player.getUniqueId(), money(3))).isTrue();
        assertThat(diamonds.balanceOf(player.getUniqueId())).isEqualTo(money(9));
    }

    @Test
    @DisplayName("renamed diamonds are not money, so they neither count nor pay")
    void renamedDiamondsPayNothing() {
        ItemStack renamed = new ItemStack(Material.DIAMOND, 10);
        ItemMeta meta = renamed.getItemMeta();
        meta.displayName(Component.text("Lucky"));
        renamed.setItemMeta(meta);
        player.getInventory().addItem(renamed);

        assertThat(diamonds.balanceOf(player.getUniqueId())).isEqualTo(money(0));
        assertThat(diamonds.take(player.getUniqueId(), money(5)))
                .describedAs("nothing plain to take, so nothing is paid")
                .isFalse();
        assertThat(player.getInventory().getItem(0))
                .isNotNull()
                .extracting(ItemStack::getAmount)
                .isEqualTo(10);
    }

    @Test
    @DisplayName("a take the pockets cannot cover takes nothing at all")
    void aShortTakeTakesNothing() {
        player.getInventory().addItem(new ItemStack(Material.DIAMOND, 3));

        assertThat(diamonds.take(player.getUniqueId(), money(5))).isFalse();
        assertThat(diamonds.balanceOf(player.getUniqueId())).isEqualTo(money(3));
    }

    @Test
    @DisplayName("a price of half a diamond is refused rather than rounded")
    void halfADiamondIsRefused() {
        player.getInventory().addItem(new ItemStack(Material.DIAMOND, 3));

        assertThat(diamonds.take(player.getUniqueId(), new Money(DIAMONDS, new BigDecimal("1.5"))))
                .isFalse();
        assertThat(diamonds.balanceOf(player.getUniqueId())).isEqualTo(money(3));
    }

    private static Money money(long amount) {
        return new Money(DIAMONDS, BigDecimal.valueOf(amount));
    }
}
