package com.uxplima.plots.adapter.inbound.gui;

import org.bukkit.entity.Player;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
@FunctionalInterface
public interface PanelOpener {

    void open(Player player, PlotId plot);
}
