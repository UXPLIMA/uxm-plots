package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;

import com.uxplima.plots.domain.safety.ItemFacts;
import com.uxplima.plots.domain.safety.ItemLimits;
import com.uxplima.plots.domain.safety.ItemRule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

/**
 * The measure opens what an item carries.
 *
 * <p>Requirement twenty's crash item cleaner measured a bundle full of crash books as a bundle, and a bundle
 * draws its contents in the tooltip of whoever hovers over it: a client crashed on a book it never touched.
 * MockBukkit does not write book pages, so the thing carried here is an unbreakable sword, which it does.
 */
final class ItemMeasureTest {

    private static final ItemLimits ALL = new ItemLimits(Set.of(ItemRule.values()), 12_000, 50, 12, 8, 10, 100.0d);

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a bundle carrying an unbreakable sword is measured with the sword in it")
    void aBundleIsOpened() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta never = sword.getItemMeta();
        never.setUnbreakable(true);
        sword.setItemMeta(never);
        ItemStack bundle = new ItemStack(Material.BUNDLE);
        BundleMeta holding = (BundleMeta) bundle.getItemMeta();
        holding.setItems(List.of(sword));
        bundle.setItemMeta(holding);

        ItemFacts facts = ItemMeasure.of(bundle, ALL);

        assertThat(facts.unbreakable())
                .describedAs("what the bundle carries is judged with it, the way its tooltip shows it")
                .isTrue();
    }

    @Test
    @DisplayName("an ordinary item is measured as it always was")
    void anOrdinaryItem() {
        ItemFacts facts = ItemMeasure.of(new ItemStack(Material.DIAMOND, 12), ALL);

        assertThat(facts.stackSize()).isEqualTo(12);
        assertThat(facts.bookPages()).isZero();
    }
}
