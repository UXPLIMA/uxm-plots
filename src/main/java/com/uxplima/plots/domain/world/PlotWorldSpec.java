package com.uxplima.plots.domain.world;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.VisitPolicy;
import org.jspecify.annotations.NullMarked;

/**
 * One plot world as its file describes it: the grid, what the ground is made of, what the roads and walls
 * are, and how many plots one player may hold here.
 *
 * <p>Every one of these belongs to the world and not to the plugin. A server runs a world of small plots for
 * beginners and a world of large ones for builders, and the only thing they share is the code that reads
 * them. That is why nothing on this record has a counterpart in {@code config.conf}.
 *
 * <p>The grid, the layers and the materials cannot change once the world exists. The generator has already
 * written them into chunks, so a later edit would leave the new plots looking nothing like the old ones. The
 * loader compares them against what the world was generated with and refuses the change with the reason,
 * which is the one thing every vendor in this market documents and then allows anyway.
 *
 * @param world the world this describes, as the server names it
 * @param grid where the plots and the roads are
 * @param layers what the ground is made of
 * @param walls the ring around a plot
 * @param roadMaterial the surface of the road between plots
 * @param biome the biome the generator paints, as the server names it
 * @param maxPlotsPerPlayer how many plots one player may hold in this world, zero for no limit of its own
 * @param flagDefaults what a flag is here when a plot has not said otherwise, holding only what this world
 *     disagrees with
 * @param lockedFlags the flags a plot may not change in this world, which is how an operator keeps a rule
 *     the whole world has to follow
 * @param entities how many entities one plot here may hold
 * @param price what a plot costs here, and what a refund gives back
 * @param starterTemplate the layout a plot in this world starts with, or blank for bare ground
 * @param gameMode what this world does to the game mode of whoever walks into it
 * @param pregen whether this world generates ahead of its players, and how carefully
 * @param guardEdits whether a world editor's edits are held inside the plot somebody may build on
 * @param wallsEditable whether whoever may build on a plot may also break and place on its wall
 * @param visitPolicy the gate a plot here starts with, before its owner has said anything
 * @param patterns what each surface is made of when it is more than one block
 * @param biomes the biomes a plot owner may pick from in this world
 * @param createWorld whether the plugin creates this world when the server does not already have it
 * @param design what is built over the layers, walls and road of every cell, or {@link WorldDesign#NONE}
 */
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

    /**
     * The layout a plot in this world starts with, when it starts with one.
     *
     * <p>Empty for a world that hands out bare ground, which is every world until an operator writes a
     * name. A name the operator has since deleted is the same as no name: a claim is not the moment to
     * refuse somebody a plot because a file is missing.
     */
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

    /**
     * What {@code flag} is on a plot of this world that has not said otherwise.
     *
     * <p>The world's own value when it has one, and the flag's shipped value when it does not. So an
     * operator writes only what they disagree with, and a flag added in a later release arrives with a
     * sensible value rather than with nothing.
     */
    public boolean defaultFor(PlotFlag flag) {
        Objects.requireNonNull(flag, "flag");
        return flagDefaults.getOrDefault(flag, flag.shippedDefault());
    }

    /** Whether a plot in this world may change {@code flag} at all. */
    public boolean isLocked(PlotFlag flag) {
        return lockedFlags.contains(Objects.requireNonNull(flag, "flag"));
    }

    /** Whether this world caps how many plots one player may hold here. */
    public boolean hasOwnLimit() {
        return maxPlotsPerPlayer > 0;
    }

    /**
     * What the generator wrote into the chunks, which is the part of this file that cannot change later.
     *
     * <p>Two worlds whose shape agrees can swap their remaining settings freely. Two worlds whose shape does
     * not can only agree by being generated again, so the loader compares exactly this and nothing else.
     */
    public Shape shape() {
        return new Shape(grid, layers, walls, roadMaterial, biome, design.name());
    }

    /**
     * The same world, on the shape it was actually generated with.
     *
     * <p>What the file says about the shape is a wish; what the chunks hold is a fact. When the two
     * disagree this is how the fact wins, and everything else the operator wrote is still taken from the
     * file, because a price and a plot limit can change on a world that is already on the ground.
     */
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

    /**
     * The same world with its design read.
     *
     * <p>A world file names its design and the loader reads it, so the spec a file gives first carries the
     * name alone. This is where the loader hands the design itself back.
     */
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

    /**
     * What this world offers for one face of a plot, in the order the operator wrote them.
     *
     * <p>Empty for a face the operator wrote no catalogue for, which is every face until they write one.
     */
    public List<BlockPattern> patternsFor(Surface surface) {
        Objects.requireNonNull(surface, "surface");
        return patterns.getOrDefault(surface, List.of());
    }

    /**
     * The pattern an owner asked for, when this world offers one by that name for that face.
     *
     * <p>Matched without case, because a player types what they read. A world that offers none hands back
     * nothing for every name, which is what a world whose operator has written no catalogue does.
     */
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

    /**
     * The biome an owner asked for, when this world offers one by that name.
     *
     * <p>Matched without case, because a player types what they read. A world that offers none hands back
     * nothing for every name, which is what a world whose operator has written no catalogue does.
     */
    public java.util.Optional<BiomeChoice> biomeChoice(String id) {
        Objects.requireNonNull(id, "id");
        for (BiomeChoice choice : biomes) {
            if (choice.id().equalsIgnoreCase(id.trim())) {
                return java.util.Optional.of(choice);
            }
        }
        return java.util.Optional.empty();
    }

    /**
     * The settled part of a world, kept apart so a change to it can be refused by name.
     *
     * @param design the name of the world's design, blank for none
     */
    @NullMarked
    public record Shape(
            PlotGrid grid, WorldLayers layers, PlotWalls walls, String roadMaterial, String biome, String design) {

        public Shape {
            Objects.requireNonNull(design, "design");
        }
    }
}
