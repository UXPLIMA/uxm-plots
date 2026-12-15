package com.uxplima.plots.domain.world;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.VisitPolicy;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record PlotWorldSpec(
        String world,
        PlotGrid grid,
        WorldLayers layers,
        PlotWalls walls,
        String roadMaterial,
        String biome,
        int maxPlotsPerPlayer,
        Map<PlotFlag, Boolean> flagDefaults,
        Set<PlotFlag> lockedFlags,
        EntityLimits entities,
        PlotPrice price,
        String starterTemplate,
        ForcedGameMode gameMode,
        PregenPlan pregen,
        boolean guardEdits,
        boolean wallsEditable,
        VisitPolicy visitPolicy,
        Map<Surface, List<BlockPattern>> patterns,
        List<BiomeChoice> biomes,
        boolean createWorld,
        WorldDesign design) {

    public java.util.Optional<String> starter() {
        return starterTemplate.isBlank() ? java.util.Optional.empty() : java.util.Optional.of(starterTemplate);
    }

    public PlotWorldSpec {
        Objects.requireNonNull(flagDefaults, "flagDefaults");
        Objects.requireNonNull(lockedFlags, "lockedFlags");
        Objects.requireNonNull(entities, "entities");
        Objects.requireNonNull(price, "price");
        Objects.requireNonNull(starterTemplate, "starterTemplate");
        Objects.requireNonNull(gameMode, "gameMode");
        Objects.requireNonNull(visitPolicy, "visitPolicy");
        Objects.requireNonNull(pregen, "pregen");
        Objects.requireNonNull(patterns, "patterns");
        patterns = Map.copyOf(patterns);
        Objects.requireNonNull(biomes, "biomes");
        biomes = List.copyOf(biomes);
        flagDefaults = Map.copyOf(flagDefaults);
        lockedFlags = Set.copyOf(lockedFlags);
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(grid, "grid");
        Objects.requireNonNull(layers, "layers");
        Objects.requireNonNull(walls, "walls");
        Objects.requireNonNull(roadMaterial, "roadMaterial");
        Objects.requireNonNull(biome, "biome");
        Objects.requireNonNull(design, "design");
        if (world.isBlank()) {
            throw new IllegalArgumentException("a plot world names no world");
        }
        if (roadMaterial.isBlank()) {
            throw new IllegalArgumentException("a plot world names no road material");
        }
        if (biome.isBlank()) {
            throw new IllegalArgumentException("a plot world names no biome");
        }
        if (maxPlotsPerPlayer < 0) {
            throw new IllegalArgumentException("a plot limit cannot be negative, got " + maxPlotsPerPlayer);
        }
    }

    public boolean defaultFor(PlotFlag flag) {
        Objects.requireNonNull(flag, "flag");
        return flagDefaults.getOrDefault(flag, flag.shippedDefault());
    }

    public boolean isLocked(PlotFlag flag) {
        return lockedFlags.contains(Objects.requireNonNull(flag, "flag"));
    }

    public boolean hasOwnLimit() {
        return maxPlotsPerPlayer > 0;
    }

    public Shape shape() {
        return new Shape(grid, layers, walls, roadMaterial, biome, design.name());
    }

    public PlotWorldSpec withShape(Shape shape) {
        Objects.requireNonNull(shape, "shape");
        return new PlotWorldSpec(
                world,
                shape.grid(),
                shape.layers(),
                shape.walls(),
                shape.roadMaterial(),
                shape.biome(),
                maxPlotsPerPlayer,
                flagDefaults,
                lockedFlags,
                entities,
                price,
                starterTemplate,
                gameMode,
                pregen,
                guardEdits,
                wallsEditable,
                visitPolicy,
                patterns,
                biomes,
                createWorld,
                shape.design().equals(design.name()) ? design : WorldDesign.named(shape.design()));
    }

    public PlotWorldSpec withDesign(WorldDesign design) {
        Objects.requireNonNull(design, "design");
        if (!design.name().equals(this.design.name())) {
            throw new IllegalArgumentException("the world " + world + " was generated with the design '"
                    + this.design.name() + "', not '" + design.name() + "'");
        }
        return new PlotWorldSpec(
                world,
                grid,
                layers,
                walls,
                roadMaterial,
                biome,
                maxPlotsPerPlayer,
                flagDefaults,
                lockedFlags,
                entities,
                price,
                starterTemplate,
                gameMode,
                pregen,
                guardEdits,
                wallsEditable,
                visitPolicy,
                patterns,
                biomes,
                createWorld,
                design);
    }

    public List<BlockPattern> patternsFor(Surface surface) {
        Objects.requireNonNull(surface, "surface");
        return patterns.getOrDefault(surface, List.of());
    }

    public java.util.Optional<BlockPattern> pattern(Surface surface, String id) {
        Objects.requireNonNull(surface, "surface");
        Objects.requireNonNull(id, "id");
        for (BlockPattern pattern : patternsFor(surface)) {
            if (pattern.id().equalsIgnoreCase(id.trim())) {
                return java.util.Optional.of(pattern);
            }
        }
        return java.util.Optional.empty();
    }

    public java.util.Optional<BiomeChoice> biomeChoice(String id) {
        Objects.requireNonNull(id, "id");
        for (BiomeChoice choice : biomes) {
            if (choice.id().equalsIgnoreCase(id.trim())) {
                return java.util.Optional.of(choice);
            }
        }
        return java.util.Optional.empty();
    }

    @NullMarked
    public record Shape(
            PlotGrid grid, WorldLayers layers, PlotWalls walls, String roadMaterial, String biome, String design) {

        public Shape {
            Objects.requireNonNull(design, "design");
        }
    }
}
