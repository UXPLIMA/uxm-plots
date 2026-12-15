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

@NullMarked
public final class FindFreePlot {

    private final PlotRepository plots;

    public FindFreePlot(PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
    }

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
