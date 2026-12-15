package com.uxplima.plots.adapter.inbound;

import java.util.Objects;

import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotEntities {

    private PlotEntities() {}

    public static int countOfType(World world, PlotBounds bounds, EntityType type) {
        Objects.requireNonNull(type, "type");
        return count(world, bounds, entity -> entity.getType() == type);
    }

    public static int countAll(World world, PlotBounds bounds) {
        return count(world, bounds, entity -> true);
    }

    private static int count(World world, PlotBounds bounds, java.util.function.Predicate<Entity> wanted) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(bounds, "bounds");
        BoundingBox box = new BoundingBox(
                bounds.minX(),
                world.getMinHeight(),
                bounds.minZ(),
                bounds.maxX() + 1.0d,
                world.getMaxHeight(),
                bounds.maxZ() + 1.0d);
        int found = 0;
        for (Entity entity : world.getNearbyEntities(box)) {
            if (entity instanceof Player || entity.getType() == EntityType.ITEM) {
                continue;
            }
            if (wanted.test(entity)) {
                found++;
            }
        }
        return found;
    }
}
