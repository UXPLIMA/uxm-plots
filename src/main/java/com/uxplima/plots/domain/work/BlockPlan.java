package com.uxplima.plots.domain.work;

import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface BlockPlan {

    int lowestY();

    int highestY();

    Optional<String> materialAt(int blockX, int y, int blockZ);

    default long size(long area) {
        return area * (highestY() - lowestY() + 1L);
    }
}
