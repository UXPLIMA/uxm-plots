package com.uxplima.plots.domain.safety;

import java.util.Objects;
import java.util.Optional;

public final class ItemCheck {

    private ItemCheck() {}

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
