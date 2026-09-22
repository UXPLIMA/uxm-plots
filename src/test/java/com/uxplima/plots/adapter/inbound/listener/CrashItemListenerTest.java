package com.uxplima.plots.adapter.inbound.listener;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.safety.ItemLimits;
import com.uxplima.plots.domain.safety.ItemRule;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.slf4j.helpers.NOPLogger;

/**
 * A crash item is stopped at the doors where somebody else would have to draw it.
 *
 * <p>Requirement twenty. The inventory door read the item already in the slot, and the creative inventory puts
 * a new item there from the cursor, one the client wrote itself: a plot world hands out creative, so that was
 * the way in. And dropping one, which puts it in front of everybody near, was no door at all.
 *
 * <p>An unbreakable sword stands in for the crash item, because MockBukkit writes that and does not write the
 * pages of a book.
 */
final class CrashItemListenerTest {

    private static final PlotWorldSpec CREATIVE = Worlds.of("creative");

    private ServerMock server;
    private PlayerMock player;
    private CrashItemListener listener;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        server.addSimpleWorld("creative");
        player = server.addPlayer();
        player.teleport(server.getWorld("creative").getSpawnLocation());
        listener = new CrashItemListener(
                new PlotLocations(worlds()),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new Effects(NOPLogger.NOP_LOGGER, server, new DirectScheduler(), CrashItemListenerTest::noMoney),
                () -> new ItemLimits(Set.of(ItemRule.UNBREAKABLE), 12_000, 50, 12, 8, 10, 100.0d),
                List::of,
                NOPLogger.NOP_LOGGER);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an item the creative inventory writes into a slot is taken on the way in")
    void theCreativeInventoryIsADoor() {
        ItemStack written = unbreakable();
        InventoryCreativeEvent event = creative(written);

        listener.onClick(event);

        org.mockito.Mockito.verify(event).setCancelled(true);
        assertThat(written.getAmount())
                .describedAs("the slot held nothing and the item arrived from the cursor, which the door never read")
                .isZero();
    }

    @Test
    @DisplayName("a dropped one is taken before anybody near has to draw it")
    void droppingIsADoor() {
        Item dropped = player.getWorld().dropItem(player.getLocation(), unbreakable());

        listener.onDrop(new PlayerDropItemEvent(player, dropped));

        assertThat(dropped.isValid())
                .describedAs("the dropped item is gone from the world")
                .isFalse();
    }

    @Test
    @DisplayName("an item put into a frame or onto a stand is taken before it goes on show")
    void anEntityIsADoor() {
        ItemStack held = unbreakable();
        player.getInventory().setItemInMainHand(held);
        org.bukkit.event.player.PlayerInteractEntityEvent event =
                org.mockito.Mockito.mock(org.bukkit.event.player.PlayerInteractEntityEvent.class);
        org.mockito.Mockito.when(event.getPlayer()).thenReturn(player);
        org.mockito.Mockito.when(event.getHand()).thenReturn(org.bukkit.inventory.EquipmentSlot.HAND);

        listener.onUseOn(event);

        org.mockito.Mockito.verify(event).setCancelled(true);
        assertThat(player.getInventory().getItemInMainHand().getAmount())
                .describedAs("the use door saw blocks and air, and a frame on a wall is neither")
                .isZero();
    }

    @Test
    @DisplayName("an ordinary item goes into a frame as it always did")
    void anOrdinaryItemGoesOnShow() {
        player.getInventory().setItemInMainHand(new ItemStack(Material.STONE, 3));
        org.bukkit.event.player.PlayerInteractEntityEvent event =
                org.mockito.Mockito.mock(org.bukkit.event.player.PlayerInteractEntityEvent.class);
        org.mockito.Mockito.when(event.getPlayer()).thenReturn(player);
        org.mockito.Mockito.when(event.getHand()).thenReturn(org.bukkit.inventory.EquipmentSlot.HAND);

        listener.onUseOn(event);

        org.mockito.Mockito.verify(event, org.mockito.Mockito.never()).setCancelled(true);
        assertThat(player.getInventory().getItemInMainHand().getAmount()).isEqualTo(3);
    }

    @Test
    @DisplayName("an ordinary item is left alone at both doors")
    void ordinaryItemsPass() {
        ItemStack stone = new ItemStack(Material.STONE, 12);
        InventoryCreativeEvent event = creative(stone);
        Item dropped = player.getWorld().dropItem(player.getLocation(), new ItemStack(Material.STONE));

        listener.onClick(event);
        listener.onDrop(new PlayerDropItemEvent(player, dropped));

        org.mockito.Mockito.verify(event, org.mockito.Mockito.never()).setCancelled(true);
        assertThat(stone.getAmount()).isEqualTo(12);
        assertThat(dropped.isValid()).isTrue();
    }

    /**
     * A creative inventory writing {@code arriving} into an empty slot.
     *
     * <p>Mocked because MockBukkit cannot build one: the event's constructor asks the view to convert a slot,
     * and MockBukkit's view does not, which reports the test as skipped rather than run.
     */
    private InventoryCreativeEvent creative(ItemStack arriving) {
        InventoryCreativeEvent event = org.mockito.Mockito.mock(InventoryCreativeEvent.class);
        org.mockito.Mockito.when(event.getWhoClicked()).thenReturn(player);
        org.mockito.Mockito.when(event.getCurrentItem()).thenReturn(null);
        org.mockito.Mockito.when(event.getCursor()).thenReturn(arriving);
        return event;
    }

    private static ItemStack unbreakable() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta never = sword.getItemMeta();
        never.setUnbreakable(true);
        sword.setItemMeta(never);
        return sword;
    }

    private static PlotWorlds worlds() {
        return new PlotWorlds() {
            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return CREATIVE.world().equals(world) ? Optional.of(CREATIVE) : Optional.empty();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return List.of(CREATIVE);
            }
        };
    }

    private static Currencies noMoney() {
        return new Currencies() {
            @Override
            public Optional<Currency> find(CurrencyId id) {
                return Optional.empty();
            }

            @Override
            public Optional<Currency> preferred() {
                return Optional.empty();
            }
        };
    }
}
