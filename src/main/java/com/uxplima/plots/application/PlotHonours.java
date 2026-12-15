package com.uxplima.plots.application;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotHonours {

    @NullMarked
    public record Honour(int places, int best, int points) {

        public static final Honour NONE = new Honour(0, 0, 0);

        public boolean any() {
            return places > 0;
        }
    }

    private final Supplier<List<ArchivedBuild>> archive;
    private final Supplier<List<Integer>> pointsPerPlace;

    private final Function<PlotId, Optional<UUID>> heldBy;

    private volatile Map<PlotId, Honour> won = Map.of();

    public PlotHonours(
            Supplier<List<ArchivedBuild>> archive,
            Supplier<List<Integer>> pointsPerPlace,
            Function<PlotId, Optional<UUID>> heldBy) {
        this.archive = Objects.requireNonNull(archive, "archive");
        this.pointsPerPlace = Objects.requireNonNull(pointsPerPlace, "pointsPerPlace");
        this.heldBy = Objects.requireNonNull(heldBy, "heldBy");
    }

    public Honour of(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return won.getOrDefault(plot, Honour.NONE);
    }

    public void rebuild() {
        List<Integer> points = pointsPerPlace.get();
        Map<PlotId, Honour> found = new HashMap<>();
        for (ArchivedBuild build : archive.get()) {
            int worth = build.place() >= 1 && build.place() <= points.size() ? points.get(build.place() - 1) : 0;
            if (worth <= 0) {
                continue;
            }
            if (!stillTheirs(build)) {
                continue;
            }
            Honour before = found.getOrDefault(build.plot(), Honour.NONE);
            int best = before.best() == 0 ? build.place() : Math.min(before.best(), build.place());
            found.put(build.plot(), new Honour(before.places() + 1, best, before.points() + worth));
        }
        won = Map.copyOf(found);
    }

    private boolean stillTheirs(ArchivedBuild build) {
        return heldBy.apply(build.plot()).filter(build.builders()::contains).isPresent();
    }

    public int honoured() {
        return won.size();
    }
}
