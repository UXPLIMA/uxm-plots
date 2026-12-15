package com.uxplima.plots.domain.safety;

import java.util.Objects;
import java.util.Set;

public record ItemLimits(
        Set<ItemRule> on,
        int bookCharacters,
        int bookPages,
        int fireworkExplosions,
        int potionEffects,
        int potionLevel,
        double attribute) {

    public static final ItemLimits OFF = new ItemLimits(Set.of(), 12_000, 50, 12, 8, 10, 100.0d);

    public ItemLimits {
        Objects.requireNonNull(on, "on");
        on = Set.copyOf(on);
    }

    public boolean asks(ItemRule rule) {
        Objects.requireNonNull(rule, "rule");
        return on.contains(rule);
    }

    public boolean asksAnything() {
        return !on.isEmpty();
    }
}
