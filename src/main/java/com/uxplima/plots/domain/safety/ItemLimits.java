package com.uxplima.plots.domain.safety;

import java.util.Objects;
import java.util.Set;

/**
 * What the operator decided counts as too much.
 *
 * <p>Every number here is theirs, because every one of them is a judgement about their server. A thousand
 * characters is a short story on one server and a paragraph on another; twelve explosions is a firework
 * display on one and a crash on another. What this plugin knows is the shape of the question.
 *
 * <p>A rule that is not in {@code on} is not asked. That is requirement twenty one written down: every one
 * of these switches off on its own, and a server that wants none of it turns them all off and pays nothing
 * for them.
 *
 * @param on which rules are asked at all
 * @param bookCharacters how much text a book may carry
 * @param bookPages how many pages it may have
 * @param fireworkExplosions how many explosions a firework may have
 * @param potionEffects how many effects a potion may carry
 * @param potionLevel the strongest effect level it may carry, counting from one
 * @param attribute the largest attribute modifier an item may have
 */
public record ItemLimits(
        Set<ItemRule> on,
        int bookCharacters,
        int bookPages,
        int fireworkExplosions,
        int potionEffects,
        int potionLevel,
        double attribute) {

    /** What is asked when an operator has written nothing: nothing at all. */
    public static final ItemLimits OFF = new ItemLimits(Set.of(), 12_000, 50, 12, 8, 10, 100.0d);

    public ItemLimits {
        Objects.requireNonNull(on, "on");
        on = Set.copyOf(on);
    }

    /** Whether one rule is asked at all. */
    public boolean asks(ItemRule rule) {
        Objects.requireNonNull(rule, "rule");
        return on.contains(rule);
    }

    /** Whether anything at all is asked, which is what lets a listener stop before it measures. */
    public boolean asksAnything() {
        return !on.isEmpty();
    }
}
