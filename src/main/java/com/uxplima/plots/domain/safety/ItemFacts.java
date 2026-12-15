package com.uxplima.plots.domain.safety;

import java.util.Objects;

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

    public static final ItemFacts PLAIN = new ItemFacts(0, 0, 0, 1, 64, false, 0, 0, 0.0d, false);

    public ItemFacts {
        if (stackLimit < 1) {
            throw new IllegalArgumentException("an item that may be stacked " + stackLimit + " high is not an item");
        }
    }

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
