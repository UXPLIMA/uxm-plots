package com.uxplima.plots.domain.snapshot;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.work.BlockPlan;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record MovedSnapshot(BlockSnapshot from, PlotBounds onto, int ontoLowestY, int ontoHighestY)
        implements BlockPlan {

    public MovedSnapshot {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(onto, "onto");
        if (ontoHighestY < ontoLowestY) {
            throw new IllegalArgumentException("the top " + ontoHighestY + " is below the floor " + ontoLowestY);
        }
    }

    @Override
    public int lowestY() {
        return ontoLowestY;
    }

    @Override
    public int highestY() {
        long tall = (long) from.highestY() - from.lowestY();
        return (int) Math.min(ontoHighestY, ontoLowestY + tall);
    }

    @Override
    public Optional<String> materialAt(int blockX, int y, int blockZ) {
        if (!onto.contains(blockX, blockZ) || y < ontoLowestY || y > highestY()) {
            return Optional.empty();
        }
        int fromX = from.bounds().minX() + (blockX - onto.minX());
        int fromZ = from.bounds().minZ() + (blockZ - onto.minZ());
        int fromY = from.lowestY() + (y - ontoLowestY);
        return from.materialAt(fromX, fromY, fromZ);
    }
}
