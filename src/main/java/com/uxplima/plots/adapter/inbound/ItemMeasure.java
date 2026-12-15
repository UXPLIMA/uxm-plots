package com.uxplima.plots.adapter.inbound;

import java.util.Objects;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.SkullMeta;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.domain.safety.ItemFacts;
import com.uxplima.plots.domain.safety.ItemLimits;
import com.uxplima.plots.domain.safety.ItemRule;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ItemMeasure {

    private ItemMeasure() {}

    public static ItemFacts of(ItemStack stack, ItemLimits limits) {
        Objects.requireNonNull(stack, "stack");
        Objects.requireNonNull(limits, "limits");
        return measured(stack, limits, 0);
    }

    private static final int DEEPEST = 2;

    private static ItemFacts measured(ItemStack stack, ItemLimits limits, int depth) {
        ItemFacts facts = alone(stack, limits);
        if (depth >= DEEPEST || !stack.hasItemMeta()) {
            return facts;
        }
        for (ItemStack inner : carriedBy(stack.getItemMeta())) {
            if (inner != null && !inner.getType().isAir()) {
                facts = facts.worst(measured(inner, limits, depth + 1));
            }
        }
        return facts;
    }

    private static java.util.List<ItemStack> carriedBy(@org.jspecify.annotations.Nullable ItemMeta meta) {
        if (meta instanceof org.bukkit.inventory.meta.BundleMeta bundle) {
            return bundle.getItems();
        }
        if (meta instanceof org.bukkit.inventory.meta.BlockStateMeta held
                && held.hasBlockState()
                && held.getBlockState() instanceof org.bukkit.block.Container container) {
            return java.util.Arrays.asList(container.getSnapshotInventory().getContents());
        }
        return java.util.List.of();
    }

    private static ItemFacts alone(ItemStack stack, ItemLimits limits) {

        ItemFacts facts = ItemFacts.PLAIN.stacked(stack.getAmount(), Math.max(1, stack.getMaxStackSize()));
        if (!stack.hasItemMeta()) {
            return facts;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return facts;
        }
        if (limits.asks(ItemRule.CRASH_BOOK) && meta instanceof BookMeta book) {
            facts = facts.book(charactersIn(book), book.getPageCount());
        }
        if (limits.asks(ItemRule.SUSPICIOUS_POTION) && meta instanceof PotionMeta potion) {
            facts = facts.potion(potion.getCustomEffects().size(), strongestIn(potion));
        }
        return facts.with(
                limits.asks(ItemRule.BROKEN_FIREWORK) ? explosionsIn(meta) : 0,
                limits.asks(ItemRule.UNBREAKABLE) && meta.isUnbreakable(),
                limits.asks(ItemRule.OVERPOWERED_ATTRIBUTE) ? strongestAttributeOn(meta) : 0.0d,
                limits.asks(ItemRule.CUSTOM_SKULL) && isCustomSkull(stack, meta));
    }

    private static int charactersIn(BookMeta book) {
        int characters = 0;
        for (Component page : book.pages()) {
            characters +=
                    PlainTextComponentSerializer.plainText().serialize(page).length();
        }
        return characters;
    }

    private static int strongestIn(PotionMeta potion) {
        int strongest = 0;
        for (org.bukkit.potion.PotionEffect effect : potion.getCustomEffects()) {
            strongest = Math.max(strongest, effect.getAmplifier() + 1);
        }
        return strongest;
    }

    private static int explosionsIn(ItemMeta meta) {
        return meta instanceof FireworkMeta firework ? firework.getEffectsSize() : 0;
    }

    private static double strongestAttributeOn(ItemMeta meta) {
        if (!meta.hasAttributeModifiers()) {
            return 0.0d;
        }
        double strongest = 0.0d;
        var modifiers = meta.getAttributeModifiers();
        if (modifiers == null) {
            return 0.0d;
        }
        for (org.bukkit.attribute.AttributeModifier modifier : modifiers.values()) {
            strongest = Math.max(strongest, Math.abs(modifier.getAmount()));
        }
        return strongest;
    }

    private static boolean isCustomSkull(ItemStack stack, ItemMeta meta) {
        if (stack.getType() != Material.PLAYER_HEAD || !(meta instanceof SkullMeta skull)) {
            return false;
        }
        com.destroystokyo.paper.profile.PlayerProfile profile = skull.getPlayerProfile();
        return profile != null && !profile.getProperties().isEmpty();
    }
}
