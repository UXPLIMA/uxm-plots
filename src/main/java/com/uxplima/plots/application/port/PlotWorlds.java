package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.jspecify.annotations.NullMarked;

/**
 * Every plot world this server runs, as the files describe them.
 *
 * <p>A port rather than the file reader itself, because every rule above it asks the same two questions and
 * neither of them is about a disk: is this world one of ours, and what shape is it. A test answers both from
 * a map.
 */
@NullMarked
public interface PlotWorlds {

    /** The world by the name the server uses, or empty when the server's world is not one of ours. */
    Optional<PlotWorldSpec> find(String world);

    /** Every plot world, in a stable order, so a menu and a log read the same way twice. */
    List<PlotWorldSpec> all();

    /** Whether this world is one of ours, which is the first question every listener asks. */
    default boolean isPlotWorld(String world) {
        return find(world).isPresent();
    }
}
