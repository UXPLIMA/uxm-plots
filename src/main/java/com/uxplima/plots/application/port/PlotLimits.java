package com.uxplima.plots.application.port;

import java.util.UUID;

import org.jspecify.annotations.NullMarked;

/**
 * How many plots a player may hold.
 *
 * <p>The two numbers are already worked out by the time they arrive here: whatever the world file sets,
 * whatever number the player's own permission node carries, and whatever they have bought. This plugin
 * knows no rank name and never will, so the node is the operator's to name and the adapter behind this port
 * is the one place that reads it.
 *
 * <p>Zero means no limit. It is the answer a world that sets none gives, and it reads better at the call
 * site than a sentinel of minus one.
 */
@NullMarked
public interface PlotLimits {

    /** How many plots {@code player} may hold in {@code world}, or zero for no limit. */
    int inWorld(UUID player, String world);

    /** How many plots {@code player} may hold across every world, or zero for no limit. */
    int everywhere(UUID player);
}
