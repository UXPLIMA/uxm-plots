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

/**
 * Reading one item stack into numbers.
 *
 * <p>The whole of the server side of the crash item check. It measures and never judges: what counts as
 * too much is the operator's and the judging is in the domain, so the rules can be argued about in a test
 * rather than by handing somebody a book on a running server.
 *
 * <p>It reads the stack once and writes down everything, rather than once per rule. Seven rules asking the
 * same stack would read the same NBT seven times on every inventory click, and an inventory click is the
 * busiest event on a creative server.
 *
 * <p>It asks nothing the operator has turned off. A server running none of this pays for one branch.
 */
@NullMarked
public final class ItemMeasure {

    private ItemMeasure() {}

    /**
     * Everything worth knowing about a stack.
     *
     * <p>Called on the thread that owns the item, which is always the region ticking whoever is holding
     * it: an inventory belongs to a player and a player belongs to a region.
     */
    public static ItemFacts of(ItemStack stack, ItemLimits limits) {
        Objects.requireNonNull(stack, "stack");
        Objects.requireNonNull(limits, "limits");
        return measured(stack, limits, 0);
    }

    /**
     * How deep a carrier is opened: a bundle in a shulker box, and no further.
     *
     * <p>The game allows that much nesting, and a limit is what keeps a box of boxes from being a way to
     * make this walk the whole of an inventory's worth of NBT on every click.
     */
    private static final int DEEPEST = 2;

    /**
     * One stack and, when it carries others, what it carries.
     *
     * <p>A shulker box or a bundle full of crash books was an ordinary item here: the measure never looked
     * inside. A bundle draws its contents in the tooltip, so a player hovering over one crashed on a book
     * they never touched.
     */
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

    /** What an item carries: a container's inventory, or a bundle's items. Nothing for anything else. */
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

    /** The stack on its own, which is everything this measured before it looked inside carriers. */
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

    /** How much text a book carries, counted as a reader would see it rather than as it is serialised. */
    private static int charactersIn(BookMeta book) {
        int characters = 0;
        for (Component page : book.pages()) {
            characters +=
                    PlainTextComponentSerializer.plainText().serialize(page).length();
        }
        return characters;
    }

    /** The strongest effect on a potion, counting from one so a first level effect reads as one. */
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

    /**
     * The largest modifier on an item, as an absolute number.
     *
     * <p>Absolute because the dangerous ones go both ways: armour of a thousand and a movement speed of
     * minus a thousand are both an item nobody should be handed, and a check that only looked upward would
     * miss half of them.
     */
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

    /**
     * Whether a head carries a texture the server would have to fetch.
     *
     * <p>A head with an owner the server already knows is an ordinary head and stays. What this catches is
     * the profile with a texture written into it, which is the one a chest full of makes the server ask a
     * web service about, on whatever thread opened the chest.
     */
    private static boolean isCustomSkull(ItemStack stack, ItemMeta meta) {
        if (stack.getType() != Material.PLAYER_HEAD || !(meta instanceof SkullMeta skull)) {
            return false;
        }
        com.destroystokyo.paper.profile.PlayerProfile profile = skull.getPlayerProfile();
        return profile != null && !profile.getProperties().isEmpty();
    }
}
