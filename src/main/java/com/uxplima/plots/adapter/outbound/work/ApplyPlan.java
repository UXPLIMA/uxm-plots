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

@NullMarked
public final class ApplyPlan implements BlockTask {

    private final BlockPlan plan;
    private final Map<String, Optional<Wanted>> resolved = new HashMap<>();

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
