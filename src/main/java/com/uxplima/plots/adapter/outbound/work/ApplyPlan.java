package com.uxplima.plots.adapter.outbound.work;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.Material;
import org.bukkit.World;

import com.uxplima.plots.domain.work.BlockPlan;
import org.jspecify.annotations.NullMarked;

/**
 * Writes what a plan says.
 *
 * <p>The materials are resolved once per job rather than once per block. A plan speaks in names because it
 * is domain; turning a name into a {@link Material} is a map lookup, and half a million of them is a cost
 * worth paying once.
 *
 * <p>A block that is already what the plan wants is left alone. On a reset most of the column is air that
 * is already air, and writing it again would be a block update for nothing, which on a large plot is most
 * of the work.
 */
@NullMarked
public final class ApplyPlan implements BlockTask {

    private final BlockPlan plan;
    private final Map<String, Material> resolved = new HashMap<>();

    public ApplyPlan(BlockPlan plan) {
        this.plan = Objects.requireNonNull(plan, "plan");
    }

    @Override
    public int lowestY() {
        return plan.lowestY();
    }

    @Override
    public int highestY() {
        return plan.highestY();
    }

    @Override
    public boolean visit(World world, int blockX, int y, int blockZ) {
        Optional<String> wanted = plan.materialAt(blockX, y, blockZ);
        if (wanted.isEmpty()) {
            return false;
        }
        Material material = resolved.computeIfAbsent(wanted.get(), ApplyPlan::resolve);
        org.bukkit.block.Block block = world.getBlockAt(blockX, y, blockZ);
        if (block.getType() == material) {
            return false;
        }
        block.setType(material, false);
        return true;
    }

    /**
     * A material name to a material.
     *
     * <p>A name the server does not have becomes air rather than an exception. A plan is built from a file
     * an operator wrote, and one bad name should cost that one block rather than leave a plot half written.
     */
    private static Material resolve(String name) {
        Material found = Material.matchMaterial(name.toUpperCase(Locale.ROOT));
        return found == null || !found.isBlock() ? Material.AIR : found;
    }
}
