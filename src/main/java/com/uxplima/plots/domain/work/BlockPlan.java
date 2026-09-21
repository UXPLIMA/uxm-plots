package com.uxplima.plots.domain.work;

import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * What a block operation wants the world to look like when it is finished.
 *
 * <p>A plan decides and nothing else. It sets no block, it knows no world and it takes no time, so every
 * question about what a reset produces is answered in a test rather than on a running server. The runner
 * that carries it out knows nothing about what it is carrying.
 *
 * <p>An empty answer means "leave whatever is there". That is what lets a plan touch one layer, or only the
 * ring around a plot, without either spelling out the whole column or the runner learning about shapes.
 */
@NullMarked
public interface BlockPlan {

    /** The lowest block this plan has anything to say about. */
    int lowestY();

    /** The highest block this plan has anything to say about. */
    int highestY();

    /**
     * What belongs at a position, or empty to leave it alone.
     *
     * <p>The name is a material name rather than a server type, because a plan is domain and a material is
     * the platform's. The runner resolves it once per plan rather than once per block.
     */
    Optional<String> materialAt(int blockX, int y, int blockZ);

    /** How many blocks this plan will look at over one plot, which is what a progress line reads. */
    default long size(long area) {
        return area * (highestY() - lowestY() + 1L);
    }
}
