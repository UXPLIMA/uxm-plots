package com.uxplima.plots.domain.world;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * How many entities one plot may hold.
 *
 * <p>Entities are the cheapest way to bring a creative server down and the hardest one to find afterwards.
 * Nobody builds a lag machine out of blocks; they build it out of four hundred minecarts, and the server
 * dies quietly a week later with nothing in the log to say which plot did it.
 *
 * <p>Two numbers and a table. The table names what an operator cares about, the default covers everything
 * they did not name, and the total is the ceiling over all of it: a plot with eight cows, eight sheep and
 * eight chickens is inside every per type cap and may still be more than the world wants.
 *
 * <p>Zero means no limit, at every level, which is the same reading as everywhere else in this plugin.
 *
 * @param perTypeDefault how many of one kind a plot may hold when the table does not name it
 * @param total how many of everything a plot may hold, zero for no ceiling
 * @param perType the kinds an operator named, by the server's own name for them
 */
@NullMarked
public record EntityLimits(int perTypeDefault, int total, Map<String, Integer> perType) {

    public EntityLimits {
        Objects.requireNonNull(perType, "perType");
        if (perTypeDefault < 0) {
            throw new IllegalArgumentException("entities.default cannot be negative, got " + perTypeDefault);
        }
        if (total < 0) {
            throw new IllegalArgumentException("entities.total cannot be negative, got " + total);
        }
        Map<String, Integer> folded = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, Integer> named : perType.entrySet()) {
            if (named.getValue() < 0) {
                throw new IllegalArgumentException(
                        "the limit for " + named.getKey() + " cannot be negative, got " + named.getValue());
            }
            folded.put(named.getKey().toUpperCase(Locale.ROOT), named.getValue());
        }
        perType = Map.copyOf(folded);
    }

    /** No limit at all, which is what a world that names none gets. */
    public static EntityLimits none() {
        return new EntityLimits(0, 0, Map.of());
    }

    /** How many of {@code type} one plot may hold, or zero for no limit. */
    public int forType(String type) {
        Objects.requireNonNull(type, "type");
        return perType.getOrDefault(type.toUpperCase(Locale.ROOT), perTypeDefault);
    }

    /** Whether this world limits anything at all, which is the check that skips the counting. */
    public boolean limitsAnything() {
        return total > 0 || perTypeDefault > 0 || perType.values().stream().anyMatch(limit -> limit > 0);
    }
}
