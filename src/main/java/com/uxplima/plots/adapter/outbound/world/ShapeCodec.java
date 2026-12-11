package com.uxplima.plots.adapter.outbound.world;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.world.PlotWalls;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.WorldLayer;
import com.uxplima.plots.domain.world.WorldLayers;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;

/**
 * The one reader and the one writer for the settled part of a plot world.
 *
 * <p>The shape is what the generator wrote into chunks: the grid, the ground, the walls, the road and the
 * biome. It is read from the world's own file and it is written into the world's folder the first time the
 * world is generated, and both sides go through here so the two can never mean different things by the same
 * line. A second parser for the same grammar is a second answer to "what is a layer", and the one nobody
 * reads is the one that drifts.
 *
 * <p>Nothing here knows where either file is. It is handed a node and it reads it, which is what lets the
 * world file and the world's own record be the same eight lines.
 */
final class ShapeCodec {

    /** What a layer line looks like: a material, a space, and how many blocks deep it is. */
    private static final int LAYER_PARTS = 2;

    /** How a layer line is cut. Any run of spaces, so an operator may line the file up. */
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private ShapeCodec() {}

    /** The shape this node describes, with the shipped values standing in for whatever it leaves out. */
    static PlotWorldSpec.Shape read(ConfigurationNode root) {
        return new PlotWorldSpec.Shape(
                grid(root),
                layers(root),
                walls(root.node("walls")),
                root.node("road-material").getString("SMOOTH_STONE_SLAB"),
                root.node("biome").getString("PLAINS"),
                root.node("design").getString("").trim());
    }

    /** Write the shape into {@code root}, in the same words the world file writes it in. */
    static void write(ConfigurationNode root, PlotWorldSpec.Shape shape) throws SerializationException {
        PlotGrid grid = shape.grid();
        root.node("plot-size").set(grid.plotSize());
        root.node("road-size").set(grid.roadSize());
        root.node("origin", "x").set(grid.originX());
        root.node("origin", "z").set(grid.originZ());
        root.node("bottom-y").set(shape.layers().bottomY());
        List<String> bands = new ArrayList<>();
        for (WorldLayer band : shape.layers().bands()) {
            bands.add(band.material() + " " + band.thickness());
        }
        root.node("layers").setList(String.class, bands);
        root.node("walls", "body").set(shape.walls().body());
        root.node("walls", "unclaimed-top").set(shape.walls().unclaimedTop());
        root.node("walls", "claimed-top").set(shape.walls().claimedTop());
        root.node("road-material").set(shape.roadMaterial());
        root.node("biome").set(shape.biome());
        if (!shape.design().isEmpty()) {
            root.node("design").set(shape.design());
        }
    }

    /**
     * What an operator changed, by the name they wrote it under.
     *
     * <p>Named rather than counted, because the whole value of refusing a change is telling somebody which
     * line to put back. "This world does not match" sends an operator through eight settings; "plot-size"
     * sends them to one.
     */
    static List<String> differences(PlotWorldSpec.Shape was, PlotWorldSpec.Shape now) {
        List<String> changed = new ArrayList<>();
        if (was.grid().plotSize() != now.grid().plotSize()) {
            changed.add("plot-size");
        }
        if (was.grid().roadSize() != now.grid().roadSize()) {
            changed.add("road-size");
        }
        if (was.grid().originX() != now.grid().originX()
                || was.grid().originZ() != now.grid().originZ()) {
            changed.add("origin");
        }
        if (was.layers().bottomY() != now.layers().bottomY()) {
            changed.add("bottom-y");
        }
        if (!was.layers().bands().equals(now.layers().bands())) {
            changed.add("layers");
        }
        if (!was.walls().equals(now.walls())) {
            changed.add("walls");
        }
        if (!was.roadMaterial().equals(now.roadMaterial())) {
            changed.add("road-material");
        }
        if (!was.biome().equals(now.biome())) {
            changed.add("biome");
        }
        if (!was.design().equals(now.design())) {
            changed.add("design");
        }
        return List.copyOf(changed);
    }

    private static PlotGrid grid(ConfigurationNode root) {
        return new PlotGrid(
                root.node("plot-size").getInt(64),
                root.node("road-size").getInt(7),
                root.node("origin", "x").getInt(0),
                root.node("origin", "z").getInt(0));
    }

    private static WorldLayers layers(ConfigurationNode root) {
        List<WorldLayer> bands = new ArrayList<>();
        for (ConfigurationNode line : root.node("layers").childrenList()) {
            bands.add(layer(line.getString("")));
        }
        if (bands.isEmpty()) {
            bands = List.of(new WorldLayer("BEDROCK", 1), new WorldLayer("DIRT", 2), new WorldLayer("GRASS_BLOCK", 1));
        }
        return new WorldLayers(root.node("bottom-y").getInt(-64), bands);
    }

    /**
     * One layer line: {@code "dirt 2"}.
     *
     * <p>A material and a count rather than a block of two keys, because an operator reads the ground as a
     * list from the bottom up and a list of four words is the shape that reads like one.
     */
    private static WorldLayer layer(String line) {
        // Splitter rather than String.split, which drops a trailing empty field and would read "dirt 2 "
        // as a well formed line by accident.
        List<String> parts = List.of(WHITESPACE.split(line.trim(), -1));
        if (parts.size() != LAYER_PARTS) {
            throw new IllegalArgumentException(
                    "a layer is written as a material and a depth, such as \"dirt 2\", and this reads \"" + line
                            + "\"");
        }
        try {
            return new WorldLayer(parts.get(0), Integer.parseInt(parts.get(1)));
        } catch (NumberFormatException notANumber) {
            throw new IllegalArgumentException("the depth of the layer \"" + line + "\" is not a number");
        }
    }

    private static PlotWalls walls(ConfigurationNode node) {
        return new PlotWalls(
                node.node("body").getString("SMOOTH_STONE"),
                node.node("unclaimed-top").getString("STONE_SLAB"),
                node.node("claimed-top").getString("BRICK_SLAB"));
    }
}
