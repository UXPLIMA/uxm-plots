package com.uxplima.plots.domain.safety;

import java.util.Objects;
import java.util.Optional;

/**
 * Whether an item is one of the ones that takes a server down.
 *
 * <p>Pure, and it is the whole of the judgement. The adapter measures a stack once and hands the numbers
 * here, so every question about what counts as a crash item is answered in a test rather than by somebody
 * handing somebody else a book on a running server, which is the only other way to find out.
 *
 * <p>The rules are asked in the order they are written, and the first one that holds is the answer. An item
 * that is three kinds of wrong is reported as the first kind, because a player reads one sentence and the
 * console reads one line.
 */
public final class ItemCheck {

    private ItemCheck() {}

    /**
     * Which rule this item breaks, when it breaks one.
     *
     * <p>A rule the operator has turned off is not asked, so an item that would break only that rule is a
     * perfectly ordinary item. That is what turning it off means.
     */
    public static Optional<ItemRule> against(ItemFacts facts, ItemLimits limits) {
        Objects.requireNonNull(facts, "facts");
        Objects.requireNonNull(limits, "limits");

        if (asked(limits, ItemRule.CRASH_BOOK)
                && (facts.bookCharacters() > limits.bookCharacters() || facts.bookPages() > limits.bookPages())) {
            return Optional.of(ItemRule.CRASH_BOOK);
        }
        if (asked(limits, ItemRule.BROKEN_FIREWORK) && facts.fireworkExplosions() > limits.fireworkExplosions()) {
            return Optional.of(ItemRule.BROKEN_FIREWORK);
        }
        if (asked(limits, ItemRule.ILLEGAL_STACK) && facts.stackSize() > facts.stackLimit()) {
            return Optional.of(ItemRule.ILLEGAL_STACK);
        }
        if (asked(limits, ItemRule.UNBREAKABLE) && facts.unbreakable()) {
            return Optional.of(ItemRule.UNBREAKABLE);
        }
        if (asked(limits, ItemRule.SUSPICIOUS_POTION)
                && (facts.potionEffects() > limits.potionEffects()
                        || facts.strongestPotionLevel() > limits.potionLevel())) {
            return Optional.of(ItemRule.SUSPICIOUS_POTION);
        }
        if (asked(limits, ItemRule.OVERPOWERED_ATTRIBUTE) && facts.strongestAttribute() > limits.attribute()) {
            return Optional.of(ItemRule.OVERPOWERED_ATTRIBUTE);
        }
        if (asked(limits, ItemRule.CUSTOM_SKULL) && facts.customSkullTexture()) {
            return Optional.of(ItemRule.CUSTOM_SKULL);
        }
        return Optional.empty();
    }

    private static boolean asked(ItemLimits limits, ItemRule rule) {
        return limits.asks(rule);
    }
}
