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
    private final Map<String, Optional<Material>> resolved = new HashMap<>();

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
        Optional<Material> known = resolved.computeIfAbsent(wanted.get(), ApplyPlan::resolve);
        if (known.isEmpty()) {
            return false;
        }
        Material material = known.get();
        org.bukkit.block.Block block = world.getBlockAt(blockX, y, blockZ);
        if (block.getType() == material) {
            return false;
        }
        block.setType(material, false);
        return true;
    }

    /**
     * A material name to a material, or nothing for one this server cannot place.
     *
     * <p>A name the server does not have leaves its blocks as they are. It used to become air, and a name
     * covers a whole layer rather than one block: a floor pattern with a typo in it took the floor out from
     * under a build. A plan is built from a file an operator wrote, and one bad name should cost that name's
     * blocks their change, never the blocks already standing there.
     */
    private static Optional<Material> resolve(String name) {
        Material found = Material.matchMaterial(name.toUpperCase(Locale.ROOT));
        return found == null || !found.isBlock() ? Optional.empty() : Optional.of(found);
    }
}
