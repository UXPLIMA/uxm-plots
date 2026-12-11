package com.uxplima.plots.adapter.outbound.work;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;

import com.uxplima.plots.domain.work.BlockPlan;
import org.jspecify.annotations.NullMarked;

/**
 * Writes what a plan says.
 *
 * <p>The names are resolved once per job rather than once per block. A plan speaks in names because it is
 * domain; turning a name into block data is a parse, and half a million of them is a cost worth paying once.
 *
 * <p>A name is either a material, such as {@code SMOOTH_STONE_SLAB}, or a whole block state, such as
 * {@code minecraft:oak_stairs[facing=east,half=top]}, which is what a world's design is made of. A material
 * asks for a block of that kind and is content with the one standing there whatever way it faces; a state
 * asks for exactly that state.
 *
 * <p>A block that is already what the plan wants is left alone. On a reset most of the column is air that
 * is already air, and writing it again would be a block update for nothing, which on a large plot is most
 * of the work.
 */
@NullMarked
public final class ApplyPlan implements BlockTask {

    private final BlockPlan plan;
    private final Map<String, Optional<Wanted>> resolved = new HashMap<>();

    /** What a name resolved to, and whether a block of the same kind already answers it. */
    private record Wanted(BlockData data, boolean anyState) {

        boolean isMetBy(org.bukkit.block.Block block) {
            return anyState
                    ? block.getType() == data.getMaterial()
                    : block.getBlockData().equals(data);
        }
    }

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
        Optional<Wanted> known = resolved.computeIfAbsent(wanted.get(), ApplyPlan::resolve);
        if (known.isEmpty()) {
            return false;
        }
        org.bukkit.block.Block block = world.getBlockAt(blockX, y, blockZ);
        if (known.get().isMetBy(block)) {
            return false;
        }
        block.setBlockData(known.get().data(), false);
        return true;
    }

    /**
     * A name to the block it asks for, or nothing for one this server cannot place.
     *
     * <p>A name the server does not have leaves its blocks as they are. It used to become air, and a name
     * covers a whole layer rather than one block: a floor pattern with a typo in it took the floor out from
     * under a build. A plan is built from a file an operator wrote, and one bad name should cost that name's
     * blocks their change, never the blocks already standing there.
     */
    private static Optional<Wanted> resolve(String name) {
        if (name.indexOf('[') < 0) {
            Material found = Material.matchMaterial(name);
            if (found != null) {
                return found.isBlock() ? Optional.of(new Wanted(found.createBlockData(), true)) : Optional.empty();
            }
        }
        try {
            return Optional.of(new Wanted(Bukkit.createBlockData(name), false));
        } catch (IllegalArgumentException notABlock) {
            return Optional.empty();
        }
    }
}
