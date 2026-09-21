package com.uxplima.plots.adapter.inbound.gui;

import org.bukkit.entity.Player;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Opening the plot panel, named as a seam rather than as a class.
 *
 * <p>The command is built before the windows are, because the panel's buttons reach the same gate the
 * commands do and that gate is made while the commands are wired. So the command holds this rather than the
 * panel itself, and the composition root closes the circle.
 */
@NullMarked
@FunctionalInterface
public interface PanelOpener {

    /** Show the panel for one plot. Does nothing when the windows are not built yet. */
    void open(Player player, PlotId plot);
}
