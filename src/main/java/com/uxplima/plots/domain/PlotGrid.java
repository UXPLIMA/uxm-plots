package com.uxplima.plots.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record PlotGrid(int plotSize, int roadSize, int originX, int originZ) {

    public PlotGrid {
        if (plotSize < 1) {
            throw new IllegalArgumentException("a plot is at least one block wide, got " + plotSize);
        }
        if (roadSize < 0) {
            throw new IllegalArgumentException("a road cannot be narrower than nothing, got " + roadSize);
        }
    }

    public static PlotGrid of(int plotSize, int roadSize) {
        return new PlotGrid(plotSize, roadSize, 0, 0);
    }

    public int cellSize() {
        return plotSize + roadSize;
    }

    public Optional<PlotCoordinates> plotAt(int blockX, int blockZ) {
        int offsetX = Math.floorMod(blockX - originX, cellSize());
        int offsetZ = Math.floorMod(blockZ - originZ, cellSize());
        if (offsetX >= plotSize || offsetZ >= plotSize) {
            return Optional.empty();
        }
        return Optional.of(new PlotCoordinates(
                Math.floorDiv(blockX - originX, cellSize()), Math.floorDiv(blockZ - originZ, cellSize())));
    }

    public List<PlotCoordinates> between(int blockX, int blockZ) {
        int cellX = Math.floorDiv(blockX - originX, cellSize());
        int cellZ = Math.floorDiv(blockZ - originZ, cellSize());
        boolean roadX = Math.floorMod(blockX - originX, cellSize()) >= plotSize;
        boolean roadZ = Math.floorMod(blockZ - originZ, cellSize()) >= plotSize;
        List<PlotCoordinates> sides = new ArrayList<>(4);
        sides.add(new PlotCoordinates(cellX, cellZ));
        if (roadX) {
            sides.add(new PlotCoordinates(cellX + 1, cellZ));
        }
        if (roadZ) {
            sides.add(new PlotCoordinates(cellX, cellZ + 1));
        }
        if (roadX && roadZ) {
            sides.add(new PlotCoordinates(cellX + 1, cellZ + 1));
        }
        return List.copyOf(sides);
    }

    public boolean isRoad(int blockX, int blockZ) {
        return plotAt(blockX, blockZ).isEmpty();
    }

    public PlotCoordinates nearestPlot(int blockX, int blockZ) {
        return new PlotCoordinates(nearestAxis(blockX, originX), nearestAxis(blockZ, originZ));
    }

    public PlotBounds bounds(PlotCoordinates plot) {
        int minX = originX + plot.x() * cellSize();
        int minZ = originZ + plot.z() * cellSize();
        return new PlotBounds(minX, minZ, minX + plotSize - 1, minZ + plotSize - 1);
    }

    public PlotBounds bounds(PlotCoordinates from, PlotCoordinates to) {
        return bounds(from).union(bounds(to));
    }

    public PlotBounds seamBetween(PlotCoordinates one, PlotCoordinates other) {
        int acrossX = Math.abs(one.x() - other.x());
        int acrossZ = Math.abs(one.z() - other.z());
        if (acrossX + acrossZ != 1) {
            throw new IllegalArgumentException(one + " and " + other + " are not next door to each other");
        }
        PlotBounds low = bounds(one.x() + one.z() < other.x() + other.z() ? one : other);
        PlotBounds high = bounds(one.x() + one.z() < other.x() + other.z() ? other : one);
        return acrossX == 1
                ? new PlotBounds(low.maxX(), low.minZ(), high.minX(), low.maxZ())
                : new PlotBounds(low.minX(), low.maxZ(), low.maxX(), high.minZ());
    }

    public List<PlotBounds> wallsFacing(PlotCoordinates one, PlotCoordinates other) {
        PlotBounds seam = seamBetween(one, other);
        boolean acrossX = one.z() == other.z();
        return acrossX
                ? List.of(
                        new PlotBounds(seam.minX(), seam.minZ(), seam.minX(), seam.maxZ()),
                        new PlotBounds(seam.maxX(), seam.minZ(), seam.maxX(), seam.maxZ()))
                : List.of(
                        new PlotBounds(seam.minX(), seam.minZ(), seam.maxX(), seam.minZ()),
                        new PlotBounds(seam.minX(), seam.maxZ(), seam.maxX(), seam.maxZ()));
    }

    public List<PlotBounds> piecesOf(java.util.Collection<PlotCoordinates> squares) {
        List<PlotCoordinates> sorted = squares.stream()
                .distinct()
                .sorted(java.util.Comparator.comparingInt(PlotCoordinates::x).thenComparingInt(PlotCoordinates::z))
                .toList();
        List<PlotBounds> pieces = new ArrayList<>();
        sorted.forEach(square -> pieces.add(bounds(square)));
        if (roadSize == 0) {
            return List.copyOf(pieces);
        }
        for (PlotCoordinates square : sorted) {
            for (PlotCoordinates next : List.of(
                    new PlotCoordinates(square.x() + 1, square.z()), new PlotCoordinates(square.x(), square.z() + 1))) {
                if (sorted.contains(next)) {
                    pieces.add(roadBetween(square, next));
                }
            }
        }
        for (PlotCoordinates corner : crossingsAmong(sorted)) {
            crossingAfter(corner).ifPresent(pieces::add);
        }
        return List.copyOf(pieces);
    }

    public List<PlotBounds> piecesInsideTheWalls(java.util.Collection<PlotCoordinates> squares) {
        List<PlotBounds> build = piecesOf(squares);
        List<PlotBounds> pieces = new ArrayList<>();
        for (PlotBounds piece : build) {
            int middleX = (piece.minX() + piece.maxX()) / 2;
            int middleZ = (piece.minZ() + piece.maxZ()) / 2;
            pieces.add(new PlotBounds(
                    piece.minX() + (inside(build, piece.minX() - 1, middleZ) ? 0 : 1),
                    piece.minZ() + (inside(build, middleX, piece.minZ() - 1) ? 0 : 1),
                    piece.maxX() - (inside(build, piece.maxX() + 1, middleZ) ? 0 : 1),
                    piece.maxZ() - (inside(build, middleX, piece.maxZ() + 1) ? 0 : 1)));
        }
        return List.copyOf(pieces);
    }

    public static boolean onTheOuterWall(List<PlotBounds> build, int blockX, int blockZ) {
        if (!inside(build, blockX, blockZ)) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!inside(build, blockX + dx, blockZ + dz)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean inside(List<PlotBounds> build, int blockX, int blockZ) {
        for (PlotBounds piece : build) {
            if (piece.contains(blockX, blockZ)) {
                return true;
            }
        }
        return false;
    }

    private PlotBounds roadBetween(PlotCoordinates one, PlotCoordinates other) {
        PlotBounds seam = seamBetween(one, other);
        return one.z() == other.z()
                ? new PlotBounds(seam.minX() + 1, seam.minZ(), seam.maxX() - 1, seam.maxZ())
                : new PlotBounds(seam.minX(), seam.minZ() + 1, seam.maxX(), seam.maxZ() - 1);
    }

    public Optional<PlotBounds> crossingAfter(PlotCoordinates corner) {
        if (roadSize == 0) {
            return Optional.empty();
        }
        PlotBounds here = bounds(corner);
        return Optional.of(
                new PlotBounds(here.maxX() + 1, here.maxZ() + 1, here.maxX() + roadSize, here.maxZ() + roadSize));
    }

    public static List<PlotCoordinates> crossingsAmong(java.util.Collection<PlotCoordinates> squares) {
        java.util.Set<PlotCoordinates> held = java.util.Set.copyOf(squares);
        return held.stream()
                .filter(square -> held.containsAll(cornersRound(square)))
                .sorted(java.util.Comparator.comparingInt(PlotCoordinates::x).thenComparingInt(PlotCoordinates::z))
                .toList();
    }

    public static List<PlotCoordinates> cornersRound(PlotCoordinates corner) {
        return List.of(
                corner,
                new PlotCoordinates(corner.x() + 1, corner.z()),
                new PlotCoordinates(corner.x(), corner.z() + 1),
                new PlotCoordinates(corner.x() + 1, corner.z() + 1));
    }

    public PlotCoordinates centreBlock(PlotCoordinates plot) {
        PlotBounds bounds = bounds(plot);
        return new PlotCoordinates(bounds.minX() + plotSize / 2, bounds.minZ() + plotSize / 2);
    }

    public boolean isPlotEdge(int blockX, int blockZ) {
        return plotAt(blockX, blockZ)
                .map(plot -> bounds(plot).isEdge(blockX, blockZ))
                .orElse(false);
    }

    public List<PlotCoordinates> acrossTheWall(int blockX, int blockZ) {
        Optional<PlotCoordinates> square = plotAt(blockX, blockZ);
        if (square.isEmpty()) {
            return List.of();
        }
        PlotCoordinates plot = square.get();
        PlotBounds bounds = bounds(plot);
        List<PlotCoordinates> facing = new ArrayList<>(2);
        if (blockX == bounds.minX()) {
            facing.add(plot.west());
        }
        if (blockX == bounds.maxX()) {
            facing.add(plot.east());
        }
        if (blockZ == bounds.minZ()) {
            facing.add(plot.north());
        }
        if (blockZ == bounds.maxZ()) {
            facing.add(plot.south());
        }
        return List.copyOf(facing);
    }

    private int nearestAxis(int block, int origin) {
        int cell = cellSize();
        int index = Math.floorDiv(block - origin, cell);
        int offset = Math.floorMod(block - origin, cell);
        if (offset < plotSize) {
            return index;
        }
        int backwards = offset - (plotSize - 1);
        int forwards = cell - offset;
        return forwards < backwards ? index + 1 : index;
    }
}
