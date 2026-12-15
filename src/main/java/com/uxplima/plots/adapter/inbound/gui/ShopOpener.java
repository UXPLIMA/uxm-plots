package com.uxplima.plots.adapter.inbound.gui;

import org.bukkit.entity.Player;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@FunctionalInterface
public interface ShopOpener {

    void open(Player player, @Nullable PlotId plot);
}
