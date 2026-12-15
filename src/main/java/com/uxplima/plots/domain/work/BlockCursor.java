package com.uxplima.plots.domain.work;

import java.util.Objects;

import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class BlockCursor {

    private final PlotBounds bounds;
    private final int lowestY;
    private final int highestY;

    private final int firstChunkX;
    private final int lastChunkX;
    private final int firstChunkZ;
    private final int lastChunkZ;

    private int chunkX;
    private int chunkZ;
    private int x;
    private int z;
    private int y;

    private long done;

    private boolean finished;

    public BlockCursor(PlotBounds bounds, int lowestY, int highestY) {
        this.bounds = Objects.requireNonNull(bounds, "bounds");
        if (highestY < lowestY) {
            throw new IllegalArgumentException("the highest block " + highestY + " is below the lowest " + lowestY);
        }
        this.lowestY = lowestY;
        this.highestY = highestY;
        this.firstChunkX = BlockWalk.chunkOf(bounds.minX());
        this.lastChunkX = BlockWalk.chunkOf(bounds.maxX());
        this.firstChunkZ = BlockWalk.chunkOf(bounds.minZ());
        this.lastChunkZ = BlockWalk.chunkOf(bounds.maxZ());
        this.chunkX = firstChunkX;
        this.chunkZ = firstChunkZ;
        this.x = startX();
        this.z = startZ();
        this.y = lowestY;
    }

    public boolean finished() {
        return finished;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int z() {
        return z;
    }

    public int chunkX() {
        return chunkX;
    }

    public int chunkZ() {
        return chunkZ;
    }

    public void step() {
        if (finished) {
            return;
        }
        done++;
        y++;
        if (y <= highestY) {
            return;
        }
        y = lowestY;
        z++;
        if (z <= endZ()) {
            return;
        }
        z = startZ();
        x++;
        if (x <= endX()) {
            return;
        }
        chunkZ++;
        if (chunkZ > lastChunkZ) {
            chunkZ = firstChunkZ;
            chunkX++;
            if (chunkX > lastChunkX) {
                finished = true;
                return;
            }
        }
        x = startX();
        z = startZ();
    }

    public long total() {
        return bounds.area() * (highestY - lowestY + 1L);
    }

    public long done() {
        return done;
    }

    private int startX() {
        return BlockWalk.firstIn(chunkX, bounds.minX());
    }

    private int endX() {
        return BlockWalk.lastIn(chunkX, bounds.maxX());
    }

    private int startZ() {
        return BlockWalk.firstIn(chunkZ, bounds.minZ());
    }

    private int endZ() {
        return BlockWalk.lastIn(chunkZ, bounds.maxZ());
    }
}
