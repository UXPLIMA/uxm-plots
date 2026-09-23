package com.uxplima.plots.testing;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.world.BlockPattern;
import com.uxplima.plots.domain.world.EntityLimits;
import com.uxplima.plots.domain.world.ForcedGameMode;
import com.uxplima.plots.domain.world.PlotPrice;
import com.uxplima.plots.domain.world.PlotWalls;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.PregenPlan;
import com.uxplima.plots.domain.world.Surface;
import com.uxplima.plots.domain.world.WorldLayer;
import com.uxplima.plots.domain.world.WorldLayers;

/**
 * A plot world for a test, named by the two things a test usually cares about.
 *
 * <p>It is here because {@code PlotWorldSpec} grows. Every field added to it used to break five test files
 * that each spelled the whole record out, and a test that has to be edited because a field it does not
 * care about was added is a test nobody keeps up to date. One builder, one edit.
 */
public final class Worlds {

    private Worlds() {}

    /** A plot of eight with a road of two, small enough that every coordinate can be counted by hand. */
    public static PlotWorldSpec small(String name) {
        return of(name, PlotGrid.of(8, 2), Map.of(), Set.of(), EntityLimits.none());
    }

    /** A world of the size a real one would be. */
    public static PlotWorldSpec of(String name) {
        return of(name, PlotGrid.of(32, 4), Map.of(), Set.of(), EntityLimits.none());
    }

    /** A world on a grid the test names, for a test about the grid itself. */
    public static PlotWorldSpec of(String name, PlotGrid grid) {
        return of(name, grid, Map.of(), Set.of(), EntityLimits.none());
    }

    /** The same, with its own flag defaults and locks. */
    public static PlotWorldSpec withFlags(String name, Map<PlotFlag, Boolean> defaults, Set<PlotFlag> locked) {
        return of(name, PlotGrid.of(32, 4), defaults, locked, EntityLimits.none());
    }

    /** The same, with a cap on what may stand on a plot. */
    public static PlotWorldSpec withEntityLimits(String name, EntityLimits limits) {
        return of(name, PlotGrid.of(32, 4), Map.of(), Set.of(), limits);
    }

    /** The same, charging for a plot. This is the reason the builder exists: one edit when the record grows. */
    public static PlotWorldSpec priced(String name, PlotPrice price) {
        PlotWorldSpec free = of(name);
        return new PlotWorldSpec(
                free.world(),
                free.grid(),
                free.layers(),
                free.walls(),
                free.roadMaterial(),
                free.biome(),
                free.maxPlotsPerPlayer(),
                free.flagDefaults(),
                free.lockedFlags(),
                free.entities(),
                price,
                "",
                ForcedGameMode.NONE,
                PregenPlan.OFF,
                true,
                VisitPolicy.OPEN,
                java.util.Map.of(),
                java.util.List.of(),
                false);
    }

    /** A world whose file asks the plugin to create it. */
    public static PlotWorldSpec asking(String name) {
        PlotWorldSpec quiet = of(name);
        return new PlotWorldSpec(
                quiet.world(),
                quiet.grid(),
                quiet.layers(),
                quiet.walls(),
                quiet.roadMaterial(),
                quiet.biome(),
                quiet.maxPlotsPerPlayer(),
                quiet.flagDefaults(),
                quiet.lockedFlags(),
                quiet.entities(),
                quiet.price(),
                quiet.starterTemplate(),
                quiet.gameMode(),
                quiet.pregen(),
                quiet.guardEdits(),
                quiet.visitPolicy(),
                quiet.patterns(),
                quiet.biomes(),
                true);
    }

    /** A world that offers patterns, which is the one thing a surface test needs it to have. */
    public static PlotWorldSpec withPatterns(String name, Map<Surface, List<BlockPattern>> patterns) {
        PlotWorldSpec plain = of(name);
        return new PlotWorldSpec(
                plain.world(),
                plain.grid(),
                plain.layers(),
                plain.walls(),
                plain.roadMaterial(),
                plain.biome(),
                plain.maxPlotsPerPlayer(),
                plain.flagDefaults(),
                plain.lockedFlags(),
                plain.entities(),
                plain.price(),
                plain.starterTemplate(),
                plain.gameMode(),
                plain.pregen(),
                plain.guardEdits(),
                plain.visitPolicy(),
                patterns,
                plain.biomes(),
                false);
    }

    /** A world that offers biomes, which is the one thing a biome test needs it to have. */
    public static PlotWorldSpec withBiomes(String name, List<com.uxplima.plots.domain.world.BiomeChoice> biomes) {
        PlotWorldSpec plain = of(name);
        return new PlotWorldSpec(
                plain.world(),
                plain.grid(),
                plain.layers(),
                plain.walls(),
                plain.roadMaterial(),
                plain.biome(),
                plain.maxPlotsPerPlayer(),
                plain.flagDefaults(),
                plain.lockedFlags(),
                plain.entities(),
                plain.price(),
                plain.starterTemplate(),
                plain.gameMode(),
                plain.pregen(),
                plain.guardEdits(),
                plain.visitPolicy(),
                plain.patterns(),
                biomes,
                false);
    }

    /** A world whose plots start behind a gate of its own, which is what requirement one asks for. */
    public static PlotWorldSpec gated(String name, VisitPolicy policy) {
        PlotWorldSpec plain = of(name);
        return new PlotWorldSpec(
                plain.world(),
                plain.grid(),
                plain.layers(),
                plain.walls(),
                plain.roadMaterial(),
                plain.biome(),
                plain.maxPlotsPerPlayer(),
                plain.flagDefaults(),
                plain.lockedFlags(),
                plain.entities(),
                plain.price(),
                plain.starterTemplate(),
                plain.gameMode(),
                plain.pregen(),
                plain.guardEdits(),
                policy,
                plain.patterns(),
                plain.biomes(),
                false);
    }

    /** A world that puts everybody who walks in into a game mode. */
    public static PlotWorldSpec forcing(String name, ForcedGameMode.Mode mode) {
        PlotWorldSpec plain = of(name);
        return new PlotWorldSpec(
                plain.world(),
                plain.grid(),
                plain.layers(),
                plain.walls(),
                plain.roadMaterial(),
                plain.biome(),
                plain.maxPlotsPerPlayer(),
                plain.flagDefaults(),
                plain.lockedFlags(),
                plain.entities(),
                plain.price(),
                plain.starterTemplate(),
                new ForcedGameMode(mode, List.of(), List.of()),
                PregenPlan.OFF,
                true,
                VisitPolicy.OPEN,
                java.util.Map.of(),
                java.util.List.of(),
                false);
    }

    /** A world that generates ahead of its players. */
    public static PlotWorldSpec generatingAhead(String name, PregenPlan plan) {
        PlotWorldSpec plain = of(name);
        return new PlotWorldSpec(
                plain.world(),
                plain.grid(),
                plain.layers(),
                plain.walls(),
                plain.roadMaterial(),
                plain.biome(),
                plain.maxPlotsPerPlayer(),
                plain.flagDefaults(),
                plain.lockedFlags(),
                plain.entities(),
                plain.price(),
                plain.starterTemplate(),
                plain.gameMode(),
                plan,
                plain.guardEdits(),
                plain.visitPolicy(),
                java.util.Map.of(),
                java.util.List.of(),
                false);
    }

    /** Everything a world is, for the test that needs to name all of it. */
    public static PlotWorldSpec of(
            String name,
            PlotGrid grid,
            Map<PlotFlag, Boolean> flagDefaults,
            Set<PlotFlag> lockedFlags,
            EntityLimits entities) {
        return new PlotWorldSpec(
                name,
                grid,
                new WorldLayers(
                        -64,
                        List.of(
                                new WorldLayer("BEDROCK", 1),
                                new WorldLayer("DIRT", 2),
                                new WorldLayer("GRASS_BLOCK", 1))),
                new PlotWalls("SMOOTH_STONE", "STONE_SLAB", "BRICK_SLAB"),
                "SMOOTH_STONE_SLAB",
                "PLAINS",
                0,
                flagDefaults,
                lockedFlags,
                entities,
                PlotPrice.FREE,
                "",
                ForcedGameMode.NONE,
                PregenPlan.OFF,
                true,
                VisitPolicy.OPEN,
                java.util.Map.of(),
                java.util.List.of(),
                false);
    }
}
