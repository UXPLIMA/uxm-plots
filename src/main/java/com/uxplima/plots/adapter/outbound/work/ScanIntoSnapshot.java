package com.uxplima.plots.adapter.outbound.work;

import java.util.Objects;

import org.bukkit.World;

import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotBuilder;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ScanIntoSnapshot implements BlockTask {

    private final SnapshotBuilder builder;
    private final int lowestY;
    private final int highestY;

    private int lastChunkX = Integer.MIN_VALUE;

    private int lastChunkZ = Integer.MIN_VALUE;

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
        int chunkX = blockX >> 4;
        int chunkZ = blockZ >> 4;
        if (chunkX != lastChunkX || chunkZ != lastChunkZ) {
            builder.newChunk();
            lastChunkX = chunkX;
            lastChunkZ = chunkZ;
        }
        builder.accept(world.getBlockAt(blockX, y, blockZ).getType().name());
        return false;
    }

    public BlockSnapshot build() {
        return builder.build();
    }
}
