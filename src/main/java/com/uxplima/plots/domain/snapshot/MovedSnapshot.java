package com.uxplima.plots.domain.snapshot;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.work.BlockPlan;
import org.jspecify.annotations.NullMarked;

/**
 * A snapshot put down somewhere other than where it was taken.
 *
 * <p>A {@link BlockSnapshot} answers by the coordinates it was read at, which is right for putting a plot
 * back the way it was and useless for showing somebody a build that used to be somewhere else. This shifts
 * the question: asked about a block of the plot it is being shown on, it works out which block of the
 * original that is, and answers with that.
 *
 * <p>It is anchored at the corner rather than centred. A build is made against its own edges, and a centred
 * paste on a plot one block wider would put every wall half a block off its floor pattern.
 *
 * <p>The vertical is anchored at the floor. A build made in a world whose ground is at 64 and shown in one
 * whose ground is at 0 would otherwise be sixty four blocks in the air, or buried.
 *
 * <p>A plot bigger than the original leaves the extra ground alone, which after a reset is the ground the
 * generator made. A plot smaller than the original cuts the build off at its edge: that is not a defect
 * this class can fix, and an operator who sets aside viewing plots smaller than their contest plots gets
 * what they asked for. The file the setting lives in says so.
 *
 * @param from what was kept
 * @param onto the square it is being shown on
 * @param ontoLowestY the floor of the plot it is being shown on
 * @param ontoHighestY the top of the world it is being shown in
 */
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

    /**
     * As high as the build reaches, or the top of the world, whichever comes first.
     *
     * <p>Not the top of the world outright. The walk costs one pass over every block between the two, and a
     * build twenty blocks tall shown in a world three hundred blocks tall would read fifteen times what it
     * needs to.
     */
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
        // Outside the original's own square, which is every block of a viewing plot wider than the plot the
        // build was made on. Left alone rather than filled with air, so it reads as the ground it is.
        return from.materialAt(fromX, fromY, fromZ);
    }
}
