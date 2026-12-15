package com.uxplima.plots.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ListWorlds {

    public record Row(String world, int plotSize, int roadSize, long claimed, boolean generatingAhead) {

        public Row {
            Objects.requireNonNull(world, "world");
        }
    }

    private final PlotWorlds worlds;
    private final PlotRepository plots;

    public ListWorlds(PlotWorlds worlds, PlotRepository plots) {
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.plots = Objects.requireNonNull(plots, "plots");
    }

    public List<Row> rows() {
        Map<String, Long> claimed = plots.all().stream()
                .collect(Collectors.groupingBy(plot -> plot.id().world(), Collectors.counting()));
        return worlds.all().stream().map(row(claimed)).toList();
    }

    private static Function<PlotWorldSpec, Row> row(Map<String, Long> claimed) {
        return world -> new Row(
                world.world(),
                world.grid().plotSize(),
                world.grid().roadSize(),
                claimed.getOrDefault(world.world(), 0L),
                world.pregen().runs());
    }
}
