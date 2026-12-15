package com.uxplima.plots.domain.world;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record PregenPlan(int radiusChunks, int chunksPerBatch, double tpsFloor) {

    public static final double LOWEST_FLOOR = 5.0d;

    public static final PregenPlan OFF = new PregenPlan(0, 0, 0.0d);

    public PregenPlan {
        if (radiusChunks < 0) {
            throw new IllegalArgumentException("a square cannot reach " + radiusChunks + " chunks out");
        }
        if (radiusChunks > 0) {
            chunksPerBatch = Math.max(1, chunksPerBatch);
            tpsFloor = Math.max(LOWEST_FLOOR, tpsFloor);
        }
    }

    public boolean runs() {
        return radiusChunks > 0;
    }
}
