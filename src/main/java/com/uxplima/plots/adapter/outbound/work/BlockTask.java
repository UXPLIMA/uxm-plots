package com.uxplima.plots.adapter.outbound.work;

import org.bukkit.World;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface BlockTask {

    int lowestY();

    int highestY();

    boolean visit(World world, int blockX, int y, int blockZ);
}
