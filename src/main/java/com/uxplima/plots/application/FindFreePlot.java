package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * The nearest plot nobody has taken.
 *
 * <p>The search walks outward in rings around where the player is standing, so the plot they are given is
 * next to the roads they already know rather than on the far edge of the world. Every product in this
 * market hands out the next index in a counter instead, which is why their plot worlds have a crowded
 * corner and a hundred thousand empty squares behind it.
 *
 * <p>It is bounded. A world whose every plot within reach is taken has to answer in a moment rather than
 * walking a grid that has no edge, so the caller says how many rings it may look through and an exhausted
 * search is an answer and not a hang.
 */
@NullMarked
public final class FindFreePlot {

    private final PlotRepository plots;

    public FindFreePlot(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    /**
     * The nearest unclaimed plot to {@code from}, or empty when every plot within {@code rings} is taken.
     *
     * @param world the world to search, which the caller has already checked is one of ours
     * @param from where to start, which is usually where the player is standing
     * @param rings how many rings out to look. Ring zero is {@code from} itself
     */
    public Optional<PlotId> nearest(String world, PlotCoordinates from, int rings) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(from, "from");
        if (rings < 0) {
            throw new IllegalArgumentException("cannot search " + rings + " rings");
        }
        for (int ring = 0; ring <= rings; ring++) {
            Optional<PlotId> found = searchRing(world, from, ring);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    /**
     * One ring of the square spiral.
     *
     * <p>Ring zero is the middle. Every other ring is the outline of a square, and the outline is walked
     * closest first rather than corner first: the four plots that share a road with the middle come before
     * the four corners, because a player handed the plot diagonally behind their neighbour's has to walk
     * around a block to reach it.
     *
     * <p>Ties are broken by coordinate, so two players asking at the same moment from the same place are
     * offered the same plot and the second one is refused by the claim rather than by the search.
     */
    private Optional<PlotId> searchRing(String world, PlotCoordinates from, int ring) {
        if (ring == 0) {
            return free(world, from);
        }
        List<PlotCoordinates> outline = new ArrayList<>();
        for (int x = -ring; x <= ring; x++) {
            for (int z = -ring; z <= ring; z++) {
                if (Math.abs(x) == ring || Math.abs(z) == ring) {
                    outline.add(new PlotCoordinates(from.x() + x, from.z() + z));
                }
            }
        }
        outline.sort(Comparator.comparingInt(from::distanceTo)
                .thenComparingInt(PlotCoordinates::x)
                .thenComparingInt(PlotCoordinates::z));
        for (PlotCoordinates candidate : outline) {
            Optional<PlotId> found = free(world, candidate);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private Optional<PlotId> free(String world, PlotCoordinates coordinates) {
        PlotId id = new PlotId(world, coordinates);
        return plots.find(id).isEmpty() ? Optional.of(id) : Optional.empty();
    }
}
