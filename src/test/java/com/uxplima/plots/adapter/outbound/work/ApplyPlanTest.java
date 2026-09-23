package com.uxplima.plots.adapter.outbound.work;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.bukkit.Material;
import org.bukkit.World;

import com.uxplima.plots.domain.work.BlockPlan;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

/**
 * Writing a plan changes what the plan names, and leaves standing what it cannot name.
 *
 * <p>A name the server has no block for used to be written as air. A plan speaks in names out of an operator's
 * file, and one name covers a whole layer, so a floor pattern with a typo in it took the floor out from under a
 * build. Such a name now changes nothing; the rest of the plan is written as it was.
 */
final class ApplyPlanTest {

    private World world;

    @BeforeEach
    void setUp() {
        world = MockBukkit.mock().addSimpleWorld("creative");
        world.getBlockAt(0, 64, 0).setType(Material.OAK_PLANKS);
        world.getBlockAt(1, 64, 0).setType(Material.OAK_PLANKS);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a block the plan names is written, and one already right is left alone")
    void aKnownNameIsWritten() {
        ApplyPlan apply = new ApplyPlan(plan("gold_block"));

        assertThat(apply.visit(world, 0, 64, 0)).isTrue();
        assertThat(world.getBlockAt(0, 64, 0).getType()).isEqualTo(Material.GOLD_BLOCK);
        assertThat(apply.visit(world, 0, 64, 0))
                .describedAs("already gold, nothing to change")
                .isFalse();
    }

    @Test
    @DisplayName("a name the server has no block for leaves the block standing, rather than writing air")
    void anUnknownNameChangesNothing() {
        ApplyPlan apply = new ApplyPlan(plan("quartz_blok"));

        assertThat(apply.visit(world, 1, 64, 0)).isFalse();
        assertThat(world.getBlockAt(1, 64, 0).getType()).isEqualTo(Material.OAK_PLANKS);
    }

    @Test
    @DisplayName("an item that is not a block is treated the same way")
    void anItemChangesNothing() {
        ApplyPlan apply = new ApplyPlan(plan("diamond"));

        assertThat(apply.visit(world, 1, 64, 0)).isFalse();
        assertThat(world.getBlockAt(1, 64, 0).getType()).isEqualTo(Material.OAK_PLANKS);
    }

    /** A plan that names one material at every position of one height. */
    private static BlockPlan plan(String material) {
        return new BlockPlan() {
            @Override
            public int lowestY() {
                return 64;
            }

            @Override
            public int highestY() {
                return 64;
            }

            @Override
            public Optional<String> materialAt(int blockX, int y, int blockZ) {
                return Optional.of(material);
            }
        };
    }
}
