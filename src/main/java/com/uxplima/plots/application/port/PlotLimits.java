package com.uxplima.plots.application.port;

import java.util.UUID;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface PlotLimits {

    int inWorld(UUID player, String world);

    int everywhere(UUID player);
}
