package com.uxplima.plots.adapter.inbound.gui;

import org.bukkit.entity.Player;

import org.jspecify.annotations.NullMarked;

/**
 * Opening the gallery, named as a seam rather than as a class.
 *
 * <p>The same reason {@link PanelOpener} is one: the command is built before the windows are, because a
 * window's buttons reach the gate the commands were wired with. The composition root closes the circle.
 */
@NullMarked
@FunctionalInterface
public interface GalleryOpener {

    /** Show the gallery. Does nothing when the windows are not built yet. */
    void open(Player player);
}
