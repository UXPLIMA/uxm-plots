package com.uxplima.plots.domain;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record PlotCoordinates(int x, int z) {

    public PlotCoordinates north() {
        return new PlotCoordinates(x, z - 1);
    }

    public PlotCoordinates south() {
        return new PlotCoordinates(x, z + 1);
    }

    public PlotCoordinates west() {
        return new PlotCoordinates(x - 1, z);
    }

    public PlotCoordinates east() {
        return new PlotCoordinates(x + 1, z);
    }

    public boolean touches(PlotCoordinates other) {
        int dx = Math.abs(x - other.x);
        int dz = Math.abs(z - other.z);
        return dx + dz == 1;
    }

    public int distanceTo(PlotCoordinates other) {
        return Math.abs(x - other.x) + Math.abs(z - other.z);
    }

    @Override
    public String toString() {
        return x + ";" + z;
    }
}
