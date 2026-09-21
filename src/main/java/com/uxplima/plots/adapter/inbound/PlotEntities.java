package com.uxplima.plots.adapter.inbound;

import java.util.Objects;

import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

/**
 * Counting what is standing on a plot.
 *
 * <p>The count is taken from the world rather than kept in a map, and that is deliberate. A map would have
 * to be right about every way an entity appears and every way one goes, including the ones this plugin
 * never sees: a chunk unloading, a mob despawning, another plugin removing one. A count that is wrong in
 * the safe direction lets a plot fill up; a count that is wrong in the other direction refuses a player who
 * has nothing there. Asking the world is slower and it is never wrong.
 *
 * <p>It is only ever asked when something is about to appear, which is rare, and never on a tick. It reads
 * entities, so it runs on the region that owns them, which is the thread a spawn event arrives on.
 */
@NullMarked
public final class PlotEntities {

    private PlotEntities() {}

    /** How many entities of {@code type} stand inside {@code bounds}. */
    public static int countOfType(World world, PlotBounds bounds, EntityType type) {
        Objects.requireNonNull(type, "type");
        return count(world, bounds, entity -> entity.getType() == type);
    }

    /** How many entities stand inside {@code bounds}, players and dropped items aside. */
    public static int countAll(World world, PlotBounds bounds) {
        return count(world, bounds, entity -> true);
    }

    /**
     * The shared walk.
     *
     * <p>A player is never counted: a plot that refused to let anybody in because six players were standing
     * on it would be a plot nobody could visit. A dropped item is never counted either, because items go on
     * their own and a limit that a player cannot see is a limit they cannot work around.
     */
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
