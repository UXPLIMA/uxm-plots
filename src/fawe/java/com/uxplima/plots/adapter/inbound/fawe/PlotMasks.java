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

public final class PlotMasks extends FaweMaskManager implements AutoCloseable {

    public static final String KEY = "uxmplots";

    private final EditRegions regions;

    PlotMasks(EditRegions regions) {
        super(KEY);
        this.regions = Objects.requireNonNull(regions, "regions");
    }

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
