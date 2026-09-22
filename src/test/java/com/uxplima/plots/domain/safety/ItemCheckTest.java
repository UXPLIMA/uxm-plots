package com.uxplima.plots.domain.safety;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Whether an item is one of the ones that takes a server down.
 *
 * <p>Every case here is a thing somebody hands somebody else on a creative server, and the only other way
 * to find out whether the plugin catches it is to hand somebody a crash book on a running server and see
 * whether they disconnect. That is why the judgement is pure and why this file is long.
 *
 * <p>The case that matters most is the last one: a rule turned off has to be a rule nobody pays for and
 * nobody is caught by. Requirement twenty one says every one of these switches off on its own, and a
 * plugin that kept catching an item after the operator turned the rule off would be a plugin they cannot
 * work with.
 */
final class ItemCheckTest {

    private static ItemLimits on(ItemRule... rules) {
        return new ItemLimits(Set.of(rules), 12_000, 50, 12, 8, 10, 100.0d);
    }

    @Nested
    @DisplayName("a crash book")
    final class CrashBook {

        @Test
        @DisplayName("is caught on its text")
        void onText() {
            ItemFacts book = ItemFacts.PLAIN.book(200_000, 3);

            assertThat(ItemCheck.against(book, on(ItemRule.CRASH_BOOK))).contains(ItemRule.CRASH_BOOK);
        }

        @Test
        @DisplayName("is caught on its pages, because a thousand blank pages is the same attack")
        void onPages() {
            ItemFacts book = ItemFacts.PLAIN.book(10, 900);

            assertThat(ItemCheck.against(book, on(ItemRule.CRASH_BOOK))).contains(ItemRule.CRASH_BOOK);
        }

        @Test
        @DisplayName("that somebody actually wrote is left alone")
        void areadableOne() {
            ItemFacts book = ItemFacts.PLAIN.book(4_000, 12);

            assertThat(ItemCheck.against(book, on(ItemRule.CRASH_BOOK))).isEmpty();
        }
    }

    /**
     * What an item carries is judged with it.
     *
     * <p>A shulker box or a bundle full of crash books measured as an ordinary item, and a bundle draws its
     * contents in the tooltip of whoever hovers over it. The carrier is judged by the worst thing inside.
     */
    @Nested
    @DisplayName("a carrier")
    final class Carrier {

        @Test
        @DisplayName("holding a crash book is a crash book")
        void carriesTheBook() {
            ItemFacts bundle = ItemFacts.PLAIN.stacked(1, 1).worst(ItemFacts.PLAIN.book(200_000, 3));

            assertThat(ItemCheck.against(bundle, on(ItemRule.CRASH_BOOK))).contains(ItemRule.CRASH_BOOK);
        }

        @Test
        @DisplayName("holding an illegal stack is an illegal stack, though the box itself is one of one")
        void carriesTheStack() {
            ItemFacts box = ItemFacts.PLAIN.stacked(1, 1).worst(ItemFacts.PLAIN.stacked(127, 64));

            assertThat(box.stackSize()).isEqualTo(127);
            assertThat(box.stackLimit()).isEqualTo(64);
        }

        @Test
        @DisplayName("holding ordinary things is ordinary")
        void carriesNothingWrong() {
            ItemFacts box = ItemFacts.PLAIN.stacked(1, 1).worst(ItemFacts.PLAIN.stacked(12, 64));

            assertThat(ItemCheck.against(box, on(ItemRule.values()))).isEmpty();
        }
    }

    @Nested
    @DisplayName("the rest of them")
    final class TheRest {

        @Test
        @DisplayName("a firework with too many explosions")
        void firework() {
            ItemFacts item = ItemFacts.PLAIN.with(200, false, 0.0d, false);

            assertThat(ItemCheck.against(item, on(ItemRule.BROKEN_FIREWORK))).contains(ItemRule.BROKEN_FIREWORK);
        }

        @Test
        @DisplayName("a stack past what the game allows, whatever the game allows")
        void illegalStack() {
            // The limit comes off the item rather than a number here, so an egg stacking to sixteen and a
            // stone stacking to sixty four are both judged against their own.
            assertThat(ItemCheck.against(ItemFacts.PLAIN.stacked(17, 16), on(ItemRule.ILLEGAL_STACK)))
                    .contains(ItemRule.ILLEGAL_STACK);
            assertThat(ItemCheck.against(ItemFacts.PLAIN.stacked(64, 64), on(ItemRule.ILLEGAL_STACK)))
                    .isEmpty();
        }

        @Test
        @DisplayName("an unbreakable tool")
        void unbreakable() {
            ItemFacts item = ItemFacts.PLAIN.with(0, true, 0.0d, false);

            assertThat(ItemCheck.against(item, on(ItemRule.UNBREAKABLE))).contains(ItemRule.UNBREAKABLE);
        }

        @Test
        @DisplayName("a potion with too many effects, or one strong enough to kill")
        void potion() {
            assertThat(ItemCheck.against(ItemFacts.PLAIN.potion(40, 1), on(ItemRule.SUSPICIOUS_POTION)))
                    .contains(ItemRule.SUSPICIOUS_POTION);
            assertThat(ItemCheck.against(ItemFacts.PLAIN.potion(1, 250), on(ItemRule.SUSPICIOUS_POTION)))
                    .contains(ItemRule.SUSPICIOUS_POTION);
            assertThat(ItemCheck.against(ItemFacts.PLAIN.potion(2, 2), on(ItemRule.SUSPICIOUS_POTION)))
                    .isEmpty();
        }

        @Test
        @DisplayName("an attribute far outside what the game hands out")
        void attribute() {
            ItemFacts item = ItemFacts.PLAIN.with(0, false, 5_000.0d, false);

            assertThat(ItemCheck.against(item, on(ItemRule.OVERPOWERED_ATTRIBUTE)))
                    .contains(ItemRule.OVERPOWERED_ATTRIBUTE);
        }

        @Test
        @DisplayName("a head carrying a texture the server has to fetch")
        void skull() {
            ItemFacts item = ItemFacts.PLAIN.with(0, false, 0.0d, true);

            assertThat(ItemCheck.against(item, on(ItemRule.CUSTOM_SKULL))).contains(ItemRule.CUSTOM_SKULL);
        }
    }

    @Nested
    @DisplayName("a rule that is off")
    final class TurnedOff {

        @Test
        @DisplayName("catches nothing, however bad the item is")
        void catchesNothing() {
            ItemFacts awful = ItemFacts.PLAIN
                    .book(900_000, 2_000)
                    .potion(60, 250)
                    .stacked(400, 16)
                    .with(500, true, 90_000.0d, true);

            assertThat(ItemCheck.against(awful, ItemLimits.OFF))
                    .describedAs("every one of these switches off on its own, and a plugin that kept"
                            + " catching things after the operator turned the rule off is one they cannot"
                            + " work with")
                    .isEmpty();
        }

        @Test
        @DisplayName("does not stop the ones that are on from catching")
        void theothersStillWork() {
            ItemFacts awful = ItemFacts.PLAIN.book(900_000, 2_000).with(0, true, 0.0d, false);

            assertThat(ItemCheck.against(awful, on(ItemRule.UNBREAKABLE)))
                    .describedAs("the book is enormous and the operator does not care about books")
                    .contains(ItemRule.UNBREAKABLE);
        }
    }

    @Test
    @DisplayName("an ordinary item is ordinary with every rule on")
    void anordinaryItem() {
        assertThat(ItemCheck.against(ItemFacts.PLAIN, on(ItemRule.values()))).isEmpty();
    }

    @Test
    @DisplayName("an item that is three kinds of wrong is reported as one of them")
    void oneAnswer() {
        ItemFacts awful = ItemFacts.PLAIN.book(900_000, 2_000).with(500, true, 0.0d, false);

        // A player reads one sentence and the console reads one line. Which of the three it names is not
        // worth deciding twice, so it is the first rule that holds.
        assertThat(ItemCheck.against(awful, on(ItemRule.values()))).contains(ItemRule.CRASH_BOOK);
    }
}
