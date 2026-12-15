package com.uxplima.plots.adapter.inbound.gui;

import org.bukkit.entity.Player;

import org.jspecify.annotations.NullMarked;

@NullMarked
@FunctionalInterface
public interface GalleryOpener {

    void open(Player player);
}
