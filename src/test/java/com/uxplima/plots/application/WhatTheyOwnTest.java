package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Buying a thing once and owning it for good.
 *
 * <p>The cases below are the ones that decide whether the shop is trustworthy. A second press of a button
 * that takes a second payment is the complaint that gets a plugin refunded. A payment that fails and leaves
 * the thing unlocked is a shop giving stock away whenever a wallet is briefly unreachable, and there is no
 * way back from it: nothing in this plugin can take an unlock away. And an unlock that was written before
 * the money moved is the same failure wearing a different hat.
 */
final class WhatTheyOwnTest {

    private static final Instant NOW = Instant.parse("2026-09-22T12:00:00Z");
    private static final CurrencyId DIAMONDS = new CurrencyId("diamonds");
    private static final Money SIXTEEN = new Money(DIAMONDS, BigDecimal.valueOf(16));

    private final FakeUnlockRepository unlocks = new FakeUnlockRepository();

    private final UUID buyer = UUID.randomUUID();

    /** Which nodes a player holds, so the granted case can be told from the bought one. */
    private final Set<String> granted = new java.util.HashSet<>();

    /** What a level has granted, as {@code kind/entry}, which is the fourth way of coming by one. */
    private final java.util.Set<String> earned = new java.util.LinkedHashSet<>();

    private final WhatTheyOwn owning = new WhatTheyOwn(
            unlocks,
            (player, node) -> granted.contains(node),
            (player, entry) -> earned.contains(entry),
            Clock.fixed(NOW, ZoneOffset.UTC));

    private static WhatTheyOwn.OnOffer free() {
        return new WhatTheyOwn.OnOffer("music", "cat", "", null);
    }

    private static WhatTheyOwn.OnOffer behindANode() {
        return new WhatTheyOwn.OnOffer("music", "pigstep", "uxmplots.music.pigstep", null);
    }

    private static WhatTheyOwn.OnOffer forSale() {
        return new WhatTheyOwn.OnOffer("music", "otherside", "", SIXTEEN);
    }

    @Nested
    @DisplayName("the three ways of being allowed")
    final class ThreeWays {

        @Test
        @DisplayName("free to everybody needs nothing")
        void freeToAll() {
            assertThat(owning.mayUse(buyer, free())).isTrue();
        }

        @Test
        @DisplayName("a node grants it without anybody paying")
        void granted() {
            assertThat(owning.mayUse(buyer, behindANode())).isFalse();

            granted.add("uxmplots.music.pigstep");

            assertThat(owning.mayUse(buyer, behindANode())).isTrue();
            assertThat(owning.owns(buyer, "music", "pigstep"))
                    .describedAs("granted is not owned. Losing the rank loses the disc, which is what a"
                            + " rank is for, and a shop drawing it as bought would be lying.")
                    .isFalse();
        }

        @Test
        @DisplayName("buying it is the third, and it works alongside the other two")
        void bought() {
            assertThat(owning.mayUse(buyer, forSale())).isFalse();

            owning.buy(buyer, forSale(), price -> true);

            assertThat(owning.mayUse(buyer, forSale())).isTrue();
            assertThat(owning.owns(buyer, "music", "otherside")).isTrue();
        }

        @Test
        @DisplayName("a price and a node together are two ways in, not one gate")
        void both() {
            WhatTheyOwn.OnOffer either = new WhatTheyOwn.OnOffer("music", "cat", "uxmplots.music.cat", SIXTEEN);

            granted.add("uxmplots.music.cat");

            // An operator who grants a disc to a rank and sells it to everybody else has written both, and
            // a rank holder must not have to buy what they were given.
            assertThat(owning.mayUse(buyer, either)).isTrue();
        }
    }

    @Nested
    @DisplayName("buying")
    final class Buying {

        @Test
        @DisplayName("takes the money once and writes one row")
        void once() {
            List<Money> charged = new ArrayList<>();

            owning.buy(buyer, forSale(), price -> charged.add(price));

            assertThat(charged).containsExactly(SIXTEEN);
            assertThat(unlocks.size()).isEqualTo(1);
        }

        @Test
        @DisplayName("takes nothing the second time")
        void twice() {
            List<Money> charged = new ArrayList<>();
            owning.buy(buyer, forSale(), price -> charged.add(price));

            WhatTheyOwn.Bought again = owning.buy(buyer, forSale(), price -> charged.add(price));

            assertThat(again).isEqualTo(new WhatTheyOwn.Bought.AlreadyTheirs("music", "otherside"));
            assertThat(charged)
                    .describedAs("a second press of a button must not take a second payment")
                    .hasSize(1);
            assertThat(unlocks.size()).isEqualTo(1);
        }

        @Test
        @DisplayName("writes nothing when the money did not move")
        void unpaid() {
            WhatTheyOwn.Bought outcome = owning.buy(buyer, forSale(), price -> false);

            assertThat(outcome).isEqualTo(new WhatTheyOwn.Bought.CannotAfford(SIXTEEN));
            assertThat(unlocks.size())
                    .describedAs("an unlock written before the money moved is a shop giving stock away"
                            + " whenever a wallet is briefly unreachable, and nothing here can take one back")
                    .isZero();
            assertThat(owning.owns(buyer, "music", "otherside")).isFalse();
        }

        @Test
        @DisplayName("refuses something that is not for sale rather than giving it away")
        void notForSale() {
            WhatTheyOwn.Bought outcome = owning.buy(buyer, behindANode(), price -> true);

            assertThat(outcome).isEqualTo(new WhatTheyOwn.Bought.NotForSale("music", "pigstep"));
            assertThat(unlocks.size()).isZero();
        }

        @Test
        @DisplayName("asks for the money before it writes, never after")
        void paidBeforeWritten() {
            List<String> order = new ArrayList<>();

            owning.buy(buyer, forSale(), price -> {
                order.add("paid");
                order.add(unlocks.has(buyer, "music", "otherside") ? "written" : "not written yet");
                return true;
            });

            assertThat(order).containsExactly("paid", "not written yet");
        }
    }

    @Test
    @DisplayName("one player's purchase is not another's")
    void perPlayer() {
        owning.buy(buyer, forSale(), price -> true);

        assertThat(owning.owns(UUID.randomUUID(), "music", "otherside")).isFalse();
    }

    @Test
    @DisplayName("what somebody owns is everything they bought, oldest first")
    void everything() {
        owning.buy(buyer, forSale(), price -> true);
        owning.buy(buyer, new WhatTheyOwn.OnOffer("ambience", "hearts", "", SIXTEEN), price -> true);

        assertThat(owning.everything(buyer))
                .extracting(one -> one.kind() + ":" + one.entry())
                .containsExactly("music:otherside", "ambience:hearts");
    }

    @org.junit.jupiter.api.Nested
    @DisplayName("what a level granted")
    final class EarnedByALevel {

        @Test
        @DisplayName("is a fourth way of coming by an entry, beside a node, a purchase and free")
        void alevelGrantIsAWayIn() {
            WhatTheyOwn.OnOffer sold = new WhatTheyOwn.OnOffer("music", "otherside", "", SIXTEEN);

            assertThat(owning.mayUse(buyer, sold)).isFalse();
            earned.add("music/otherside");

            assertThat(owning.mayUse(buyer, sold))
                    .describedAs("a level is the operator saying a build has earned this. It is the only"
                            + " one of the four that can go away again, because nothing is written down")
                    .isTrue();
        }

        @Test
        @DisplayName("names the kind as well as the entry, so a floor is not the disc of the same name")
        void agrantNamesItsKind() {
            earned.add("floor/cat");

            assertThat(owning.mayUse(buyer, new WhatTheyOwn.OnOffer("music", "cat", "", SIXTEEN)))
                    .describedAs("the unlock store keeps a kind and an entry for exactly this reason, and"
                            + " a level grant that dropped the kind would hand over every catalogue's"
                            + " entry of that name at once")
                    .isFalse();
            assertThat(owning.mayUse(buyer, new WhatTheyOwn.OnOffer("floor", "cat", "", SIXTEEN)))
                    .isTrue();
        }

        @Test
        @DisplayName("is not a purchase, so nothing is written down and nothing is taken back")
        void alevelGrantIsNotAPurchase() {
            earned.add("music/otherside");

            assertThat(owning.mayUse(buyer, new WhatTheyOwn.OnOffer("music", "otherside", "", SIXTEEN)))
                    .isTrue();
            assertThat(owning.owns(buyer, "music", "otherside"))
                    .describedAs("a shop draws what somebody owns differently from what they may use, and"
                            + " a level grant is the second and never the first")
                    .isFalse();
        }
    }
}
