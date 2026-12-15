package com.uxplima.plots.application.port;

import org.jspecify.annotations.NullMarked;

@NullMarked
@FunctionalInterface
public interface Chunks {

    void generate(String world, int chunkX, int chunkZ);
}
