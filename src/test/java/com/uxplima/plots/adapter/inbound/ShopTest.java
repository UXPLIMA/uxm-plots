package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.Shelves;
import com.uxplima.plots.application.port.UnlockRepository;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.shop.Offer;
import com.uxplima.plots.domain.shop.Unlock;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.slf4j.helpers.NOPLogger;

/**
 * The till takes money once for one thing, and never for something already owned.
 *
 * <p>The use case has always said that a second press takes no second payment. The till charged before it
 * asked the use case anything, so a second press on a floor already bought paid for it again and was told
 * it was already theirs. The money was the one thing that did not come back.
 */
final class ShopTest {

    private static final CurrencyId COINS = new CurrencyId("coins");
    private static final Money PRICE = new Money(COINS, new BigDecimal("10"));
    private static final Offer BRICK = new Offer("floor", "brick", "Brick", "BRICKS", "", PRICE);

    private final Map<UUID, BigDecimal> balances = new HashMap<>();
    private final List<Unlock> unlocks = new ArrayList<>();

    /** How many times money was taken, which a refund does not take back. */
    private int takes;

    /** Run inside a take, which is how another press finishing while this one pays looks from here. */
    private Runnable duringTheTake = () -> {};

    private PlayerMock shopper;
    private Shop shop;

    @BeforeEach
    void setUp() {
        shopper = MockBukkit.mock().addPlayer();
        balances.put(shopper.getUniqueId(), new BigDecimal("100"));
        WhatTheyOwn owning = new WhatTheyOwn(
                unlockStore(),
                (player, node) -> false,
                (player, node) -> false,
                Clock.fixed(Instant.parse("2026-09-22T12:00:00Z"), ZoneOffset.UTC));
        shop = new Shop(
                shelves(),
                owning,
                currencies(),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                NOPLogger.NOP_LOGGER);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("buying takes the price once and writes the unlock")
    void buysOnce() {
        shop.buy(shopper, "floor", "brick");

        assertThat(balance()).isEqualByComparingTo("90");
        assertThat(unlocks).hasSize(1);
    }

    @Test
    @DisplayName("a second press on something bought takes nothing")
    void aSecondPressIsFree() {
        shop.buy(shopper, "floor", "brick");
        shop.buy(shopper, "floor", "brick");

        assertThat(balance())
                .describedAs("the floor is theirs already, so the second press is not a second payment")
                .isEqualByComparingTo("90");
        // And not charged and handed back either. A refund can fail, and one that was never needed is a
        // chance to lose the money that nothing had to take.
        assertThat(takes)
                .describedAs("the second press never reaches the wallet")
                .isEqualTo(1);
        assertThat(unlocks).hasSize(1);
    }

    @Test
    @DisplayName("a press that races another past the question has its money put back")
    void aRaceIsPutBack() {
        // The other press writes the unlock while this one is paying, so this one passed the question asked
        // before the money and learns only afterwards that the floor was already theirs.
        duringTheTake = () -> unlocks.add(new Unlock(shopper.getUniqueId(), "floor", "brick", Instant.EPOCH));

        shop.buy(shopper, "floor", "brick");

        assertThat(balance()).isEqualByComparingTo("100");
        assertThat(unlocks).hasSize(1);
    }

    private BigDecimal balance() {
        return balances.getOrDefault(shopper.getUniqueId(), BigDecimal.ZERO);
    }

    private UnlockRepository unlockStore() {
        return new UnlockRepository() {
            @Override
            public List<Unlock> of(UUID player) {
                return unlocks.stream()
                        .filter(one -> one.player().equals(player))
                        .toList();
            }

            @Override
            public boolean has(UUID player, String kind, String entry) {
                return of(player).stream().anyMatch(one -> one.is(kind, entry));
            }

            @Override
            public void save(Unlock unlock) {
                if (!has(unlock.player(), unlock.kind(), unlock.entry())) {
                    unlocks.add(unlock);
                }
            }
        };
    }

    private static Shelves shelves() {
        return new Shelves() {
            @Override
            public List<String> kinds() {
                return List.of("floor");
            }

            @Override
            public List<Offer> of(String kind) {
                return kind.equals("floor") ? List.of(BRICK) : List.of();
            }

            @Override
            public Optional<Offer> find(String kind, String id) {
                return of(kind).stream().filter(offer -> offer.id().equals(id)).findFirst();
            }
        };
    }

    private Currencies currencies() {
        Currency coins = new Currency() {
            @Override
            public CurrencyId id() {
                return COINS;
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
                return false;
            }

            @Override
            public Money balanceOf(UUID player) {
                return new Money(COINS, balances.getOrDefault(player, BigDecimal.ZERO));
            }

            @Override
            public boolean take(UUID player, Money amount) {
                BigDecimal held = balances.getOrDefault(player, BigDecimal.ZERO);
                if (held.compareTo(amount.amount()) < 0) {
                    return false;
                }
                balances.put(player, held.subtract(amount.amount()));
                takes++;
                duringTheTake.run();
                return true;
            }

            @Override
            public boolean give(UUID player, Money amount) {
                balances.merge(player, amount.amount(), BigDecimal::add);
                return true;
            }
        };
        return new Currencies() {
            @Override
            public Optional<Currency> find(CurrencyId id) {
                return id.equals(COINS) ? Optional.of(coins) : Optional.empty();
            }

            @Override
            public Optional<Currency> preferred() {
                return Optional.of(coins);
            }
        };
    }
}
