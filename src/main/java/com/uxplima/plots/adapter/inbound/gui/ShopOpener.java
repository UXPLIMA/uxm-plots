package com.uxplima.plots.adapter.inbound.gui;

import org.bukkit.entity.Player;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Opening the shop, as a seam the command can hold before the windows exist.
 *
 * <p>The same seam the panel, the gallery and the book use, and for the same reason: the commands are
 * registered before the menus are installed, and a command holding the window itself would be a command
 * holding null for that window.
 */
@NullMarked
@FunctionalInterface
public interface ShopOpener {

    /** Show it to one player, about the plot they are standing on when they are standing on one. */
    void open(Player player, @Nullable PlotId plot);
}
