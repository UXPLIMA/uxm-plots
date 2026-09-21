package com.uxplima.plots.application;

import java.util.UUID;

import com.uxplima.plots.application.port.PlotLimits;

/** Two numbers a test sets, standing in for whatever node the player holds. */
final class FakePlotLimits implements PlotLimits {

    int perWorld;
    int total;

    FakePlotLimits(int perWorld, int total) {
        this.perWorld = perWorld;
        this.total = total;
    }

    @Override
    public int inWorld(UUID player, String world) {
        return perWorld;
    }

    @Override
    public int everywhere(UUID player) {
        return total;
    }
}
