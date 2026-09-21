package com.uxplima.plots.adapter.inbound.gui;

import org.bukkit.entity.Player;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Opening a plot's guestbook, named as a seam rather than as a class.
 *
 * <p>The same reason {@link PanelOpener} and {@link GalleryOpener} are ones: the commands are wired before
 * the windows, because a window's buttons reach the use cases the commands were wired with.
 */
@NullMarked
@FunctionalInterface
public interface BookOpener {

    /** Show the book of one plot. Does nothing when the windows are not built yet. */
    void open(Player player, PlotId plot);
}
