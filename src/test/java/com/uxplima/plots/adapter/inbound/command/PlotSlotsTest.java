package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.BuyASlot;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.PlotLimits;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.SlotRepository;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.world.PlotPrice;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;
import org.spongepowered.configurate.BasicConfigurationNode;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;

/**
 * Buying room for another plot charges once, and only when a slot can be had.
 *
 * <p>A player already at the limit used to be charged, refused by the buy, and paid back, on every try. A refund
 * is a second payment and it can fail, so the refusal known in advance is now made before the charge. The line a
 * player reads about their room says "no limit" in their own language, out of the catalogue: it used to be
 * written into the code in English, in the middle of a line every language writes for itself.
 */
final class PlotSlotsTest {

    private static final CurrencyId DIAMONDS = new CurrencyId("diamonds");
    private static final int MOST = 2;

    private final UUID buyerId = UUID.randomUUID();
    private final Player buyer = Mockito.mock(Player.class);
    private final Map<UUID, Integer> bought = new HashMap<>();
    private final Purse purse = new Purse();

    private PlotSlots slots;

    @BeforeEach
    void setUp() throws SerializationException {
        Mockito.when(buyer.getUniqueId()).thenReturn(buyerId);
        Mockito.when(buyer.locale()).thenReturn(Locale.ENGLISH);
        SlotRepository store = new SlotRepository() {
            @Override
            public int of(UUID player) {
                return bought.getOrDefault(player, 0);
            }

            @Override
            public int add(UUID player, int more) {
                return bought.merge(player, more, Integer::sum);
            }

            @Override
            public int buyers() {
                return bought.size();
            }
        };
        BuyASlot buying = new BuyASlot(
                store,
                () -> new BuyASlot.Rules(
                        new PlotPrice(
                                BigDecimal.valueOf(500),
                                BigDecimal.ZERO,
                                PlotPrice.Curve.FLAT,
                                DIAMONDS,
                                BigDecimal.ZERO),
                        MOST));
        PlotRepository plots = Mockito.mock(PlotRepository.class);
        Mockito.when(plots.ownedBy(Mockito.any())).thenReturn(List.of());
        PlotLimits uncapped = Mockito.mock(PlotLimits.class);
        Currencies currencies = new Currencies() {
            @Override
            public Optional<Currency> find(CurrencyId id) {
                return DIAMONDS.equals(id) ? Optional.of(purse) : Optional.empty();
            }

            @Override
            public Optional<Currency> preferred() {
                return Optional.of(purse);
            }
        };
        ConfigurationNode catalogue = BasicConfigurationNode.root();
        catalogue.node("plot", "slot", "no-limit").set("as many as you like");
        slots = new PlotSlots(
                buying,
                plots,
                uncapped,
                currencies,
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(Locale.ENGLISH, catalogue), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                NOPLogger.NOP_LOGGER);
        purse.balance = BigDecimal.valueOf(2000);
    }

    @Test
    @DisplayName("a slot that can be had is paid for once, and held")
    void aSlotIsBought() {
        slots.buy(buyer);

        assertThat(purse.balance).isEqualByComparingTo("1500");
        assertThat(bought).containsEntry(buyerId, 1);
    }

    @Test
    @DisplayName("a buyer who cannot pay is charged nothing and holds nothing more")
    void aBuyerWhoCannotPay() {
        purse.balance = BigDecimal.valueOf(100);

        slots.buy(buyer);

        assertThat(purse.balance).isEqualByComparingTo("100");
        assertThat(bought).doesNotContainKey(buyerId);
    }

    @Test
    @DisplayName("a buyer at the limit is refused before any money moves, so no refund is ever needed")
    void aBuyerAtTheLimitIsNeverCharged() {
        bought.put(buyerId, MOST);

        slots.buy(buyer);

        assertThat(purse.takes)
                .describedAs("no charge, and so nothing to hand back")
                .isZero();
        assertThat(purse.balance).isEqualByComparingTo("2000");
        assertThat(bought).containsEntry(buyerId, MOST);
    }

    @Test
    @DisplayName("a player with no limit reads the catalogue's word for it, not one written into the code")
    void noLimitIsTheCataloguesWord() {
        slots.show(buyer);

        assertThat(said()).anyMatch(line -> line.contains("as many as you like"));
    }

    private List<String> said() {
        ArgumentCaptor<Component> lines = ArgumentCaptor.forClass(Component.class);
        Mockito.verify(buyer, Mockito.atLeastOnce()).sendMessage(lines.capture());
        List<String> plain = new ArrayList<>();
        for (Component line : lines.getAllValues()) {
            plain.add(PlainTextComponentSerializer.plainText().serialize(line));
        }
        return plain;
    }

    /** One player's diamonds, counting how many times anything was taken. */
    private static final class Purse implements Currency {

        BigDecimal balance = BigDecimal.ZERO;
        int takes;

        @Override
        public CurrencyId id() {
            return DIAMONDS;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public boolean paysOffline() {
            return true;
        }

        @Override
        public boolean isWhole() {
            return true;
        }

        @Override
        public Money balanceOf(UUID player) {
            return new Money(DIAMONDS, balance);
        }

        @Override
        public boolean take(UUID player, Money amount) {
            if (balance.compareTo(amount.amount()) < 0) {
                return false;
            }
            takes++;
            balance = balance.subtract(amount.amount());
            return true;
        }

        @Override
        public boolean give(UUID player, Money amount) {
            balance = balance.add(amount.amount());
            return true;
        }
    }
}
