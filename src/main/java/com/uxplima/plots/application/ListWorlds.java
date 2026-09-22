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

/**
 * Every plot world this server has, with what an operator asks about each: its shape and how full it is.
 *
 * <p>The brief lists {@code uxmplots world list}. A world is a file, and the only way to learn which files the
 * plugin actually read was to look for the ones it complained about. A file that did not parse is not a world
 * here, which is the point: this is the list the plugin is running, not the folder.
 */
@NullMarked
public final class ListWorlds {

    /**
     * One world as the list says it.
     *
     * @param world its name
     * @param plotSize how wide a plot is, in blocks
     * @param roadSize how wide a road is
     * @param claimed how many of its plots somebody owns
     * @param generatingAhead whether its file generates chunks ahead of its players
     */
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

    /** Every world, in the order the plugin read them. */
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
