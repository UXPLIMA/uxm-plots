package com.uxplima.plots.domain.world;

import org.jspecify.annotations.NullMarked;

/**
 * Whether a world generates ahead of its players, and how carefully.
 *
 * <p>Generating a chunk is the most expensive thing a server does, and a world that generates ahead is a
 * world doing the expensive thing while people are playing on it. So it is done a few chunks at a time and
 * it stops on its own when the server is struggling.
 *
 * <p><b>There is no fast mode and there is no way to configure one.</b> Every plugin in this market ships a
 * switch whose own documentation says it may corrupt a world, and every one of them has a support thread
 * full of people who turned it on. The floor cannot be written lower than {@link #LOWEST_FLOOR}: an
 * operator who writes zero gets the lowest floor and a line in the console, because a floor of zero is the
 * fast mode with another name.
 *
 * @param radiusChunks how far out from the world's origin to generate, in chunks, where zero is off
 * @param chunksPerBatch how many chunks are asked for on each pass
 * @param tpsFloor the ticks per second below which the work stops until the server recovers
 */
@NullMarked
public record PregenPlan(int radiusChunks, int chunksPerBatch, double tpsFloor) {

    /**
     * The lowest floor an operator may write.
     *
     * <p>Not a preference: a bound. A server under five ticks per second is a server nobody is playing on,
     * and a pre-generator that kept going there is the switch this plugin does not ship. An operator who
     * wants to generate faster widens the batch, which costs time and not data.
     */
    public static final double LOWEST_FLOOR = 5.0d;

    /** A world that generates nothing ahead, which is every world until an operator writes otherwise. */
    public static final PregenPlan OFF = new PregenPlan(0, 0, 0.0d);

    public PregenPlan {
        if (radiusChunks < 0) {
            throw new IllegalArgumentException("a square cannot reach " + radiusChunks + " chunks out");
        }
        if (radiusChunks > 0) {
            // Clamped rather than refused. A number an operator wrote too low is a number they meant
            // something by, and losing their whole world file over it would be the worse answer.
            chunksPerBatch = Math.max(1, chunksPerBatch);
            tpsFloor = Math.max(LOWEST_FLOOR, tpsFloor);
        }
    }

    /** Whether this world has any ground to generate ahead at all. */
    public boolean runs() {
        return radiusChunks > 0;
    }
}
