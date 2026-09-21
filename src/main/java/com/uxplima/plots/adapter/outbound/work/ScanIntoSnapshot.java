package com.uxplima.plots.adapter.outbound.work;

import java.util.Objects;

import org.bukkit.World;

import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotBuilder;
import org.jspecify.annotations.NullMarked;

/**
 * Reads a plot into a snapshot.
 *
 * <p>It writes nothing, so every block counts as unchanged and a finished line reads zero. That is correct
 * rather than a quirk: taking a snapshot changes no block.
 *
 * <p>The builder is fed in the order the cursor walks and never looks back, so one pass over the plot is
 * the whole cost and what is held is a palette and two growing lists rather than the blocks.
 */
@NullMarked
public final class ScanIntoSnapshot implements BlockTask {

    private final SnapshotBuilder builder;
    private final int lowestY;
    private final int highestY;

    public ScanIntoSnapshot(SnapshotBuilder builder, int lowestY, int highestY) {
        this.builder = Objects.requireNonNull(builder, "builder");
        this.lowestY = lowestY;
        this.highestY = highestY;
    }

    @Override
    public int lowestY() {
        return lowestY;
    }

    @Override
    public int highestY() {
        return highestY;
    }

    @Override
    public boolean visit(World world, int blockX, int y, int blockZ) {
        builder.accept(world.getBlockAt(blockX, y, blockZ).getType().name());
        return false;
    }

    /**
     * The snapshot, once the whole plot has been read.
     *
     * @throws IllegalStateException when the walk did not finish
     */
    public BlockSnapshot build() {
        return builder.build();
    }
}
