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

final class ShapeCodec {

    private static final int LAYER_PARTS = 2;

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private ShapeCodec() {}

    static PlotWorldSpec.Shape read(ConfigurationNode root) {
        return new PlotWorldSpec.Shape(
                grid(root),
                layers(root),
                walls(root.node("walls")),
                root.node("road-material").getString("SMOOTH_STONE_SLAB"),
                root.node("biome").getString("PLAINS"),
                root.node("design").getString("").trim());
    }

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

    private static WorldLayer layer(String line) {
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
