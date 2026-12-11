package com.uxplima.plots.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * The arithmetic of a plot world: which plot covers a block, where a plot's corners are, and where a player
 * lands when they are sent to one.
 *
 * <p>The layout is one square of plot followed by one strip of road, repeated in both directions. Plot
 * (0, 0) covers the blocks from the origin to {@code plotSize - 1}, and the road that follows it covers the
 * next {@code roadSize}. Every pair of neighbours therefore has exactly one road between them, on the
 * negative side of the higher plot, and the pattern is the same on both sides of zero.
 *
 * <p>The origin is the operator's, because a world whose spawn lands in the middle of somebody's plot is a
 * world where the first thing a new player sees is a build they may not touch. Shifting the origin moves the
 * whole grid and changes nothing else.
 *
 * <p>This type is pure. It names no server class, it reads nothing and it holds no state, which is why every
 * rule that depends on where a block is can be proved without a world.
 *
 * @param plotSize how many blocks wide one plot is, at least one
 * @param roadSize how many blocks wide the road between two plots is, zero for a grid with no roads
 * @param originX the block the plot grid starts at, along x
 * @param originZ the block the plot grid starts at, along z
 */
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

    /** A grid whose origin is the world origin, which is what a world file that names no origin gets. */
    public static PlotGrid of(int plotSize, int roadSize) {
        return new PlotGrid(plotSize, roadSize, 0, 0);
    }

    /** One plot plus the road that follows it. Every position repeats with this period. */
    public int cellSize() {
        return plotSize + roadSize;
    }

    /**
     * The plot that covers ({@code blockX}, {@code blockZ}), or empty when the block is on a road.
     *
     * <p>A road answers empty rather than the plot beside it. The two are different places: a player may
     * stand on a road they do not own, and a claim must never be taken by standing next to it.
     */
    public Optional<PlotCoordinates> plotAt(int blockX, int blockZ) {
        int offsetX = Math.floorMod(blockX - originX, cellSize());
        int offsetZ = Math.floorMod(blockZ - originZ, cellSize());
        if (offsetX >= plotSize || offsetZ >= plotSize) {
            return Optional.empty();
        }
        return Optional.of(new PlotCoordinates(
                Math.floorDiv(blockX - originX, cellSize()), Math.floorDiv(blockZ - originZ, cellSize())));
    }

    /**
     * The plots a block lies between: the one it is in, or the two either side of a road, or the four round a
     * crossing.
     *
     * <p>A merge opens the road between two plots and builds across it, so a block on that strip belongs to
     * the build when the plots either side of it are one. Which plots those are is arithmetic and this type's
     * business; whether they are one is not, and the caller asks. The first plot named is always the one
     * the block's own cell starts with.
     */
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

    /** Whether the block stands on a road rather than inside a plot. */
    public boolean isRoad(int blockX, int blockZ) {
        return plotAt(blockX, blockZ).isEmpty();
    }

    /**
     * The plot nearest to a block, whether the block is inside one or on a road.
     *
     * <p>The auto claim uses it: a player types the command wherever they are standing, and standing on a
     * road is the usual case rather than the odd one. A block on a road rounds towards the plot whose square
     * it is closest to, and a tie goes to the lower coordinate so the answer never depends on the order the
     * axes are read in.
     */
    public PlotCoordinates nearestPlot(int blockX, int blockZ) {
        return new PlotCoordinates(nearestAxis(blockX, originX), nearestAxis(blockZ, originZ));
    }

    /** The blocks one plot covers. */
    public PlotBounds bounds(PlotCoordinates plot) {
        int minX = originX + plot.x() * cellSize();
        int minZ = originZ + plot.z() * cellSize();
        return new PlotBounds(minX, minZ, minX + plotSize - 1, minZ + plotSize - 1);
    }

    /**
     * The blocks a run of plots covers, roads included.
     *
     * <p>Merged plots are a rectangle of the grid and the roads inside it are part of the merge, so this is
     * what a merged area's protection and its block work both read. Two plots that are not part of one
     * rectangle cannot be merged, and the caller checks that before it asks.
     */
    public PlotBounds bounds(PlotCoordinates from, PlotCoordinates to) {
        return bounds(from).union(bounds(to));
    }

    /**
     * The strip between two plots next door to each other: the road, and the wall of each plot facing it.
     *
     * <p>What a merge opens and an unmerge closes, and nothing more. It was the whole of both plots, and the
     * plan that opens a seam writes air over everything it is given above the ground: every merge flattened
     * both builds, and every unmerge repainted the floor of both.
     *
     * @throws IllegalArgumentException when the two are not side by side, which a merge refuses first
     */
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

    /**
     * The wall of each of two plots next door that faces the other: the two lines of a seam that lie inside
     * the plots, without the road between them.
     *
     * <p>The part of a seam that belongs to the plots rather than to the road: what a merge takes out of each
     * plot when it opens the road between them.
     *
     * @throws IllegalArgumentException when the two are not side by side
     */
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

    /**
     * Every rectangle a merged build covers: each plot, the road between every two that are next door, and
     * the crossing in the middle of every square of four.
     *
     * <p>What a picture of a whole build is made of. The roads are taken between the walls, which belong to
     * the plots either side and are already in their pieces. A plot on its own is a list of one.
     */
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

    /**
     * The pieces of {@link #piecesOf}, each drawn in by one block on every side that is the build's outer wall.
     *
     * <p>What a world that keeps its walls lets an owner edit. A side that faces more of the same build is not
     * drawn in, because the merge took that wall out and the ground there is the owner's. A road is drawn in
     * at an end that meets a crossing outside the build, because a merge builds the outer wall across it there.
     */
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

    /**
     * Whether a block of a build is on its outer wall: inside the build, with a block beside it, corners
     * included, that is not.
     *
     * <p>What a merge writes as wall rather than ground where a road it opens meets the edge of the build, so
     * the ring round the whole build stays closed. Without it the ends of every opened road were ground, and
     * the wall had a gap the width of a road wherever one met the edge.
     *
     * @param build the pieces of the build, as {@link #piecesOf} gives them
     */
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

    /** The road between two plots next door, without the walls either side of it. */
    private PlotBounds roadBetween(PlotCoordinates one, PlotCoordinates other) {
        PlotBounds seam = seamBetween(one, other);
        return one.z() == other.z()
                ? new PlotBounds(seam.minX() + 1, seam.minZ(), seam.maxX() - 1, seam.maxZ())
                : new PlotBounds(seam.minX(), seam.minZ() + 1, seam.maxX(), seam.maxZ() - 1);
    }

    /**
     * The crossing of two roads to the south east of a plot, where four plots meet.
     *
     * <p>No seam covers it: each seam runs the length of the two plots either side of it and stops at their
     * corners. So a merge of four in a square opened four seams and left a square of road standing in the
     * middle of the build, which the protection already counts as the build's ground.
     *
     * @return empty on a grid with no roads, where plots meet at a point
     */
    public Optional<PlotBounds> crossingAfter(PlotCoordinates corner) {
        if (roadSize == 0) {
            return Optional.empty();
        }
        PlotBounds here = bounds(corner);
        return Optional.of(
                new PlotBounds(here.maxX() + 1, here.maxZ() + 1, here.maxX() + roadSize, here.maxZ() + roadSize));
    }

    /**
     * The plots whose crossing to the south east is closed in on all four sides by plots in the set.
     *
     * <p>Those are the crossings inside a merged build, each named by the plot to its north west, which is
     * the plot {@link #crossingAfter} takes.
     */
    public static List<PlotCoordinates> crossingsAmong(java.util.Collection<PlotCoordinates> squares) {
        java.util.Set<PlotCoordinates> held = java.util.Set.copyOf(squares);
        return held.stream()
                .filter(square -> held.containsAll(cornersRound(square)))
                .sorted(java.util.Comparator.comparingInt(PlotCoordinates::x).thenComparingInt(PlotCoordinates::z))
                .toList();
    }

    /** The four plots round the crossing to the south east of a plot, that plot first. */
    public static List<PlotCoordinates> cornersRound(PlotCoordinates corner) {
        return List.of(
                corner,
                new PlotCoordinates(corner.x() + 1, corner.z()),
                new PlotCoordinates(corner.x(), corner.z() + 1),
                new PlotCoordinates(corner.x() + 1, corner.z() + 1));
    }

    /**
     * Where a player stands when they are sent to a plot, in block coordinates.
     *
     * <p>The middle of the square rather than a corner: a corner puts a visitor inside whatever the owner
     * built against the wall, and the middle is the one position every plot has free at the moment it is
     * generated. The height is not this type's business, because that is a question about blocks and this
     * type knows only the grid.
     */
    public PlotCoordinates centreBlock(PlotCoordinates plot) {
        PlotBounds bounds = bounds(plot);
        return new PlotCoordinates(bounds.minX() + plotSize / 2, bounds.minZ() + plotSize / 2);
    }

    /**
     * Whether the block stands on the outermost ring of a plot, which is the wall a world paints.
     *
     * <p>A block on a road is not an edge. The wall belongs to the plot and the road belongs to nobody.
     */
    public boolean isPlotEdge(int blockX, int blockZ) {
        return plotAt(blockX, blockZ)
                .map(plot -> bounds(plot).isEdge(blockX, blockZ))
                .orElse(false);
    }

    /**
     * The plots a wall block stands between its own plot and, one for each side of the ring it is on.
     *
     * <p>Empty for a block that is not on a plot's edge. A corner faces two neighbours and lists both. A
     * merged build has no wall on a side that faces another square of the same build, because the merge
     * took it out, so whoever asks compares these against the build and not against the plot alone.
     */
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

    /** One axis of {@link #nearestPlot}, kept apart because the two axes answer the same question. */
    private int nearestAxis(int block, int origin) {
        int cell = cellSize();
        int index = Math.floorDiv(block - origin, cell);
        int offset = Math.floorMod(block - origin, cell);
        if (offset < plotSize) {
            return index;
        }
        // On the road. It belongs to the plot behind it unless the far side is strictly closer, which is
        // why the comparison is not symmetrical: a tie keeps the lower coordinate.
        int backwards = offset - (plotSize - 1);
        int forwards = cell - offset;
        return forwards < backwards ? index + 1 : index;
    }
}
