package com.uxplima.plots.adapter.inbound.fawe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.fastasyncworldedit.core.regions.FaweMask;
import com.fastasyncworldedit.core.regions.FaweMaskManager.MaskType;
import com.sk89q.worldedit.entity.Player;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.util.Location;
import com.sk89q.worldedit.world.World;
import com.uxplima.plots.adapter.inbound.EditRegions;
import com.uxplima.plots.adapter.inbound.FastAsyncWorldEditRegions;
import com.uxplima.plots.domain.PlotBounds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The plot a player stands in, in FastAsyncWorldEdit's types.
 *
 * <p>With its shipped {@code region-restrictions}, FastAsyncWorldEdit refused every edit a player made in a plot
 * world, because no plugin had named a region there. These are the regions it is handed now.
 */
final class PlotMasksTest {

    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final PlotBounds PLOT = new PlotBounds(0, 0, 7, 7);

    private final EditRegions regions = mock(EditRegions.class);

    private final World world = world();

    private static World world() {
        World world = mock(World.class);
        when(world.getName()).thenReturn("creative");
        when(world.getMinY()).thenReturn(-64);
        when(world.getMaxY()).thenReturn(319);
        return world;
    }

    private Player standingAt(int x, int z) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(OWNER);
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenReturn(new Location(world, x + 0.5, 64, z + 0.5));
        return player;
    }

    private void answering(List<PlotBounds> pieces) {
        when(regions.editable(eq(OWNER), eq("creative"), anyInt(), anyInt(), anyBoolean(), any()))
                .thenReturn(pieces);
    }

    @Test
    @DisplayName("a player in their plot is handed the plot, floor to sky, and nothing past its edge")
    void thePlotIsTheRegion() {
        answering(List.of(PLOT));

        FaweMask mask = Objects.requireNonNull(
                new PlotMasks(regions).getMask(standingAt(3, 3), MaskType.MEMBER, true), "the plot is named");

        Region region = mask.getRegion();
        assertThat(region.contains(BlockVector3.at(0, -64, 0))).isTrue();
        assertThat(region.contains(BlockVector3.at(7, 319, 7))).isTrue();
        assertThat(region.contains(BlockVector3.at(8, 64, 3)))
                .describedAs("block eight is the road")
                .isFalse();
    }

    @Test
    @DisplayName("a merged build in an L is its pieces, not the box around them")
    void anLIsNotABox() {
        Region region = PlotMasks.regionOf(
                world,
                -64,
                319,
                List.of(PLOT, new PlotBounds(10, 0, 17, 7), new PlotBounds(0, 10, 7, 17), new PlotBounds(8, 0, 9, 7)));

        assertThat(region.contains(BlockVector3.at(12, 64, 3))).isTrue();
        assertThat(region.contains(BlockVector3.at(3, 64, 12))).isTrue();
        assertThat(region.contains(BlockVector3.at(12, 64, 12)))
                .describedAs("the corner the L does not hold is somebody else's plot")
                .isFalse();
    }

    @Test
    @DisplayName("ground the player may not edit is named as no region at all")
    void nothingIsNull() {
        answering(List.of());

        assertThat(new PlotMasks(regions).getMask(standingAt(8, 3), MaskType.MEMBER, true))
                .isNull();
        answering(List.of(PLOT));
        assertThat(new PlotMasks(regions).getMask(standingAt(3, 3), MaskType.MEMBER, false))
                .describedAs("asked for the ground a player may not touch, which the boundary answers block by block")
                .isNull();
    }

    @Test
    @DisplayName("a region holds until the answer changes, and a player untrusted since is asked afresh")
    void itHoldsUntilTheAnswerChanges() {
        answering(List.of(PLOT));
        Player player = standingAt(3, 3);
        FaweMask mask = Objects.requireNonNull(
                new PlotMasks(regions).getMask(player, MaskType.MEMBER, true), "the plot is named");

        assertThat(mask.isValid(player, MaskType.MEMBER)).isTrue();
        assertThat(mask.isValid(player, MaskType.OWNER)).isFalse();
        answering(List.of());
        assertThat(mask.isValid(player, MaskType.MEMBER)).isFalse();
    }

    @Test
    @DisplayName("the name the other half builds this by, and the node it grants, are this class and its key")
    void theOtherHalfNamesThisClass() throws ReflectiveOperationException {
        // Built by name so a server without FastAsyncWorldEdit never links it: a rename here would leave the
        // other half reaching for a class that is not there, and every edit refused again.
        java.lang.reflect.Field masks = FastAsyncWorldEditRegions.class.getDeclaredField("MASKS");
        masks.setAccessible(true);
        assertThat(masks.get(null)).isEqualTo(PlotMasks.class.getName());
        assertThat(PlotMasks.class.getMethod("install", EditRegions.class).getReturnType())
                .isEqualTo(AutoCloseable.class);
        assertThat(FastAsyncWorldEditRegions.NODE)
                .describedAs("FastAsyncWorldEdit asks a player for fawe.<key> before it asks the manager anything")
                .isEqualTo("fawe." + PlotMasks.KEY);
    }
}
