package com.uxplima.plots.adapter.inbound.fawe;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.fastasyncworldedit.core.regions.FaweMask;
import com.fastasyncworldedit.core.regions.FaweMaskManager;
import com.fastasyncworldedit.core.util.WEManager;
import com.sk89q.worldedit.entity.Player;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.regions.RegionIntersection;
import com.sk89q.worldedit.world.World;
import com.uxplima.plots.adapter.inbound.EditRegions;
import com.uxplima.plots.domain.PlotBounds;
import org.jspecify.annotations.Nullable;

/**
 * The plot a player stands in, named to FastAsyncWorldEdit as the region they may edit.
 *
 * <p>FastAsyncWorldEdit asks every protection plugin registered with it for the region a player may edit, and with
 * its shipped {@code region-restrictions} it refuses an edit outside all of them. What the region is comes from
 * {@link EditRegions}, which reads nothing FastAsyncWorldEdit knows about. This half only turns its answer into
 * FastAsyncWorldEdit's types, which is why it is the only class that compiles against them.
 *
 * <p>Built by name from {@code FastAsyncWorldEditRegions}, and only when FastAsyncWorldEdit is running, so a server
 * without it never links a class of it.
 */
public final class PlotMasks extends FaweMaskManager implements AutoCloseable {

    /**
     * The name this plugin registers under. FastAsyncWorldEdit asks a player for {@code fawe.<key>} before it asks
     * this manager anything, so the node is this key under its prefix.
     */
    public static final String KEY = "uxmplots";

    private final EditRegions regions;

    PlotMasks(EditRegions regions) {
        super(KEY);
        this.regions = Objects.requireNonNull(regions, "regions");
    }

    /** Register with FastAsyncWorldEdit, and hand back what takes it off again. */
    public static AutoCloseable install(EditRegions regions) {
        PlotMasks masks = new PlotMasks(regions);
        WEManager.weManager().addManager(masks);
        return masks;
    }

    @Override
    public void close() {
        WEManager.weManager().getManagers().remove(this);
    }

    @Override
    public @Nullable FaweMask getMask(Player player, MaskType type, boolean isWhitelist) {
        if (!isWhitelist) {
            // Asked for the ground a player may not touch. There is none to name: everything outside the region
            // named above is refused already, and the exact rule is the boundary's.
            return null;
        }
        List<PlotBounds> pieces = editableFor(player, type);
        if (pieces.isEmpty()) {
            return null;
        }
        World world = player.getWorld();
        return new StillHere(regionOf(world, world.getMinY(), world.getMaxY(), pieces), pieces, type);
    }

    private List<PlotBounds> editableFor(Player player, MaskType type) {
        BlockVector3 at = player.getLocation().toBlockPoint();
        return regions.editable(
                player.getUniqueId(),
                player.getWorld().getName(),
                at.x(),
                at.z(),
                type == MaskType.OWNER,
                player::hasPermission);
    }

    /**
     * The pieces as one region, floor to sky.
     *
     * <p>A plot on its own is a cuboid. A merged build is its plots and the roads between them, which is not a
     * rectangle when three plots make an L, so it is the pieces together rather than the box around them.
     */
    static Region regionOf(@Nullable World world, int bottom, int top, List<PlotBounds> pieces) {
        List<Region> cuboids = new ArrayList<>(pieces.size());
        for (PlotBounds piece : pieces) {
            cuboids.add(new CuboidRegion(
                    world,
                    BlockVector3.at(piece.minX(), bottom, piece.minZ()),
                    BlockVector3.at(piece.maxX(), top, piece.maxZ())));
        }
        return cuboids.size() == 1 ? cuboids.get(0) : new RegionIntersection(world, cuboids);
    }

    /**
     * A region that stays good while it is still the answer.
     *
     * <p>FastAsyncWorldEdit keeps the last region it was given and asks it whether it still holds before every edit.
     * Its own answer is always no, which asks the question again each time; this asks it too, and keeps the region
     * when nothing changed. A player who was untrusted a minute ago is asked afresh and loses it.
     */
    private final class StillHere extends FaweMask {

        private final List<PlotBounds> pieces;
        private final MaskType type;

        StillHere(Region region, List<PlotBounds> pieces, MaskType type) {
            super(region);
            this.pieces = List.copyOf(pieces);
            this.type = type;
        }

        @Override
        public boolean isValid(Player player, MaskType asked) {
            return asked == type && pieces.equals(editableFor(player, asked));
        }
    }
}
