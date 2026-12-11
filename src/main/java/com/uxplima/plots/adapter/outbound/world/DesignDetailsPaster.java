package com.uxplima.plots.adapter.outbound.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import org.bukkit.Location;
import org.bukkit.World;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.world.PlotTerrain;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.WorldDesign;
import com.uxplima.uxmlib.schematic.Schematic;
import com.uxplima.uxmlib.schematic.SchematicBlockEntity;
import com.uxplima.uxmlib.schematic.SchematicEntity;
import com.uxplima.uxmlib.schematic.Vec3i;
import com.uxplima.uxmlib.schematic.paper.PasteOptions;
import com.uxplima.uxmlib.schematic.paper.SchematicPaster;
import org.jspecify.annotations.NullMarked;

/**
 * Lays the part of a design the generator cannot write into the world: what its signs say, what its chests
 * and furnaces hold, what its banners show, and the entities standing in it.
 *
 * <p>A generator writes block states and nothing else, so a sign comes out of it blank. This fills it in, once
 * the chunk stands, through the schematic paster, which reads every kind of block entity a structure file
 * carries and runs on the thread that owns the chunk.
 *
 * <p>Entities are laid only into a chunk being made. A reset or a road put back after a merge lays the block
 * entities again, because those are part of the blocks it puts back, and leaves the entities: an armour stand
 * that was knocked over belongs to whoever knocked it, and one laid again on every reset would be a second
 * one standing beside the first.
 */
@NullMarked
public final class DesignDetailsPaster {

    private static final int CHUNK = 16;

    private final DesignFiles designs;
    private final SchematicPaster paster;
    private final Consumer<String> problems;

    public DesignDetailsPaster(DesignFiles designs, SchematicPaster paster, Consumer<String> problems) {
        this.designs = Objects.requireNonNull(designs, "designs");
        this.paster = Objects.requireNonNull(paster, "paster");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    /** Lay a new chunk's details, entities included. */
    public void intoChunk(World world, PlotWorldSpec spec, int chunkX, int chunkZ) {
        int minX = chunkX * CHUNK;
        int minZ = chunkZ * CHUNK;
        into(world, spec, minX, minZ, minX + CHUNK - 1, minZ + CHUNK - 1, true);
    }

    /** Lay the block entities of a rectangle whose blocks were just put back. */
    public void into(World world, PlotWorldSpec spec, PlotBounds bounds) {
        into(world, spec, bounds.minX(), bounds.minZ(), bounds.maxX(), bounds.maxZ(), false);
    }

    private void into(World world, PlotWorldSpec spec, int minX, int minZ, int maxX, int maxZ, boolean withEntities) {
        WorldDesign design = spec.design();
        if (design.isEmpty()) {
            return;
        }
        Optional<DesignFiles.DesignDetails> found = designs.details(design.name());
        if (found.isEmpty() || found.get().isEmpty()) {
            return;
        }
        DesignFiles.DesignDetails details = found.get();
        int bottomY = new PlotTerrain(spec).groundY() - design.ground();
        int cell = design.cellSize();
        int shiftX = spec.grid().originX() - design.plotX();
        int shiftZ = spec.grid().originZ() - design.plotZ();

        List<Block> blocks = new ArrayList<>();
        for (DesignFiles.Placed placed : details.blockEntities()) {
            Vec3i pos = placed.entity().pos();
            int y = bottomY + pos.y();
            if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                continue;
            }
            for (int x = first(minX, pos.x() + shiftX, cell); x <= maxX; x += cell) {
                for (int z = first(minZ, pos.z() + shiftZ, cell); z <= maxZ; z += cell) {
                    blocks.add(new Block(x, y, z, placed));
                }
            }
        }
        List<Standing> standing = new ArrayList<>();
        if (withEntities) {
            for (SchematicEntity entity : details.entities()) {
                double y = bottomY + entity.y();
                int column = (int) Math.floor(entity.x());
                int row = (int) Math.floor(entity.z());
                for (int x = first(minX, column + shiftX, cell); x <= maxX; x += cell) {
                    for (int z = first(minZ, row + shiftZ, cell); z <= maxZ; z += cell) {
                        standing.add(new Standing(x + (entity.x() - column), y, z + (entity.z() - row), entity));
                    }
                }
            }
        }
        if (blocks.isEmpty() && standing.isEmpty()) {
            return;
        }
        paste(world, details, blocks, standing, withEntities);
    }

    private void paste(
            World world,
            DesignFiles.DesignDetails details,
            List<Block> blocks,
            List<Standing> standing,
            boolean withEntities) {
        int lowX = Integer.MAX_VALUE;
        int lowY = Integer.MAX_VALUE;
        int lowZ = Integer.MAX_VALUE;
        int highX = Integer.MIN_VALUE;
        int highY = Integer.MIN_VALUE;
        int highZ = Integer.MIN_VALUE;
        for (Block block : blocks) {
            lowX = Math.min(lowX, block.x());
            lowY = Math.min(lowY, block.y());
            lowZ = Math.min(lowZ, block.z());
            highX = Math.max(highX, block.x());
            highY = Math.max(highY, block.y());
            highZ = Math.max(highZ, block.z());
        }
        for (Standing entity : standing) {
            lowX = Math.min(lowX, (int) Math.floor(entity.x()));
            lowY = Math.min(lowY, (int) Math.floor(entity.y()));
            lowZ = Math.min(lowZ, (int) Math.floor(entity.z()));
            highX = Math.max(highX, (int) Math.floor(entity.x()));
            highY = Math.max(highY, (int) Math.floor(entity.y()));
            highZ = Math.max(highZ, (int) Math.floor(entity.z()));
        }
        Schematic.Builder builder = Schematic.builder(highX - lowX + 1, highY - lowY + 1, highZ - lowZ + 1)
                .dataVersion(details.dataVersion());
        for (Block block : blocks) {
            Vec3i at = new Vec3i(block.x() - lowX, block.y() - lowY, block.z() - lowZ);
            builder.block(at.x(), at.y(), at.z(), block.placed().state());
            SchematicBlockEntity entity = block.placed().entity();
            builder.blockEntity(new SchematicBlockEntity(at, entity.id(), entity.data()));
        }
        for (Standing entity : standing) {
            builder.entity(new SchematicEntity(
                    entity.x() - lowX,
                    entity.y() - lowY,
                    entity.z() - lowZ,
                    entity.entity().id(),
                    entity.entity().data()));
        }
        PasteOptions options =
                PasteOptions.DEFAULT.withPasteAir(false).withBiomes(false).withEntities(withEntities);
        String where = world.getName() + " at " + lowX + ", " + lowZ;
        paster.paste(builder.build(), new Location(world, lowX, lowY, lowZ), options)
                .exceptionally(failed -> {
                    problems.accept("the design's signs and block entities could not be laid in " + where + ": "
                            + failed.getMessage());
                    return null;
                });
    }

    /** The first block at or after {@code min} that falls on {@code offset} of a repeat {@code cell} long. */
    private static int first(int min, int offset, int cell) {
        return min + Math.floorMod(offset - min, cell);
    }

    private record Block(int x, int y, int z, DesignFiles.Placed placed) {}

    private record Standing(double x, double y, double z, SchematicEntity entity) {}
}
