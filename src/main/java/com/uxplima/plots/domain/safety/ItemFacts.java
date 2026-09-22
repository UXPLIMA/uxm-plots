package com.uxplima.plots.domain.safety;

import java.util.Objects;

/**
 * What was measured about one item, as numbers.
 *
 * <p>Nothing here is a server type. The adapter reads the stack once and writes down these eight numbers,
 * and the rules are decided from them, so every question about what counts as a crash item is settled in a
 * test rather than by handing somebody a book on a running server.
 *
 * <p>It is measured once per item rather than per rule. An adapter that asked the stack again for each rule
 * would read the same NBT seven times on every inventory click.
 *
 * @param bookCharacters how much text a written book carries, or zero when it is not one
 * @param bookPages how many pages it has
 * @param fireworkExplosions how many explosions a firework has, or zero when it is not one
 * @param stackSize how many are in the stack
 * @param stackLimit how many the game says may be
 * @param unbreakable whether it never wears out
 * @param potionEffects how many effects a potion carries
 * @param strongestPotionLevel the highest amplifier among them, counting from one
 * @param strongestAttribute the largest attribute modifier on it, as an absolute number
 * @param customSkullTexture whether it is a head carrying a texture the server would have to fetch
 */
public record ItemFacts(
        int bookCharacters,
        int bookPages,
        int fireworkExplosions,
        int stackSize,
        int stackLimit,
        boolean unbreakable,
        int potionEffects,
        int strongestPotionLevel,
        double strongestAttribute,
        boolean customSkullTexture) {

    /** An item with nothing remarkable about it, which is what a test starts from. */
    public static final ItemFacts PLAIN = new ItemFacts(0, 0, 0, 1, 64, false, 0, 0, 0.0d, false);

    public ItemFacts {
        if (stackLimit < 1) {
            throw new IllegalArgumentException("an item that may be stacked " + stackLimit + " high is not an item");
        }
    }

    /** The same facts with the book measured. */
    public ItemFacts book(int characters, int pages) {
        return new ItemFacts(
                characters,
                pages,
                fireworkExplosions,
                stackSize,
                stackLimit,
                unbreakable,
                potionEffects,
                strongestPotionLevel,
                strongestAttribute,
                customSkullTexture);
    }

    /** The same facts, stacked this high out of that limit. */
    public ItemFacts stacked(int size, int limit) {
        return new ItemFacts(
                bookCharacters,
                bookPages,
                fireworkExplosions,
                size,
                limit,
                unbreakable,
                potionEffects,
                strongestPotionLevel,
                strongestAttribute,
                customSkullTexture);
    }

    /** The same facts with a potion measured. */
    public ItemFacts potion(int effects, int strongest) {
        return new ItemFacts(
                bookCharacters,
                bookPages,
                fireworkExplosions,
                stackSize,
                stackLimit,
                unbreakable,
                effects,
                strongest,
                strongestAttribute,
                customSkullTexture);
    }

    /** The same facts with one thing set, which is what the adapter's builder does. */
    public ItemFacts with(int explosions, boolean neverWearsOut, double attribute, boolean skull) {
        return new ItemFacts(
                bookCharacters,
                bookPages,
                explosions,
                stackSize,
                stackLimit,
                neverWearsOut,
                potionEffects,
                strongestPotionLevel,
                attribute,
                skull);
    }

    /**
     * These facts and another item's together, keeping the worst of each.
     *
     * <p>For an item that carries others: a shulker box, a bundle. What is inside travels with it, and a
     * bundle's contents are drawn in the tooltip of whoever looks at it, so a crash book in a bundle crashes
     * a client that never clicked the book. The carrier is judged by the worst thing it carries.
     *
     * <p>A stack is the one kept whole rather than mixed: whichever is further past its own limit, so a
     * shulker of a legal size holding an illegal stack reads as the illegal stack.
     */
    public ItemFacts worst(ItemFacts inner) {
        Objects.requireNonNull(inner, "inner");
        boolean innerStackWorse = inner.stackSize - inner.stackLimit > stackSize - stackLimit;
        return new ItemFacts(
                Math.max(bookCharacters, inner.bookCharacters),
                Math.max(bookPages, inner.bookPages),
                Math.max(fireworkExplosions, inner.fireworkExplosions),
                innerStackWorse ? inner.stackSize : stackSize,
                innerStackWorse ? inner.stackLimit : stackLimit,
                unbreakable || inner.unbreakable,
                Math.max(potionEffects, inner.potionEffects),
                Math.max(strongestPotionLevel, inner.strongestPotionLevel),
                Math.max(strongestAttribute, inner.strongestAttribute),
                customSkullTexture || inner.customSkullTexture);
    }

    @Override
    public String toString() {
        return Objects.toString(
                "item[chars=" + bookCharacters + " pages=" + bookPages + " explosions=" + fireworkExplosions
                        + " stack=" + stackSize + "/" + stackLimit + " unbreakable=" + unbreakable
                        + " effects=" + potionEffects + " level=" + strongestPotionLevel
                        + " attribute=" + strongestAttribute + " skull=" + customSkullTexture + "]");
    }
}
