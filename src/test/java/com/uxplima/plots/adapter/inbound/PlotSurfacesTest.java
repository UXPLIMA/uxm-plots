package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.BlockPattern;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.Surface;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;

/**
 * Laying a floor, a wall, a border or the ground an owner chose.
 *
 * <p>A name the world does not offer, and one the owner has not unlocked, write nothing. Only the ground can bury
 * a build, so only the ground is photographed first, and the blocks go down only once the picture is on the disk.
 */
final class PlotSurfacesTest {

    private static final BlockPattern OAK =
            new BlockPattern("oak", List.of(new BlockPattern.Weighted("OAK_PLANKS", 1)), 1, "");
    private static final BlockPattern CLAY =
            new BlockPattern("clay", List.of(new BlockPattern.Weighted("CLAY", 1)), 1, "");
    private static final PlotWorldSpec SPEC =
            Worlds.withPatterns("creative", Map.of(Surface.FLOOR, List.of(OAK), Surface.GROUND, List.of(CLAY)));

    private final PlotId plot = PlotId.of("creative", 0, 0);
    private final PlotOperations operations = Mockito.mock(PlotOperations.class);
    private final WhatTheyOwn owning = Mockito.mock(WhatTheyOwn.class);
    private final StringBuilder photographed = new StringBuilder();

    private boolean pictureWritten = true;
    private PlayerMock owner;
    private PlotSurfaces surfaces;

    @BeforeEach
    void setUp() {
        owner = MockBukkit.mock().addPlayer();
        Mockito.when(owning.mayUse(Mockito.any(), Mockito.any())).thenReturn(true);
        surfaces = new PlotSurfaces(
                operations,
                (where, world, then, failed) -> {
                    photographed.append(where);
                    (pictureWritten ? then : failed).run();
                },
                owning,
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                square -> Set.of(square));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a floor is laid straight away, with no picture, because it buries nothing")
    void aFloorIsLaid() {
        surfaces.lay(owner, plot, SPEC, Surface.FLOOR, "oak");

        verifyLaid(Surface.FLOOR, 1);
        assertThat(photographed.toString()).isEmpty();
    }

    @Test
    @DisplayName("the ground is photographed first, and a failed picture lays nothing")
    void theGroundWaitsForItsPicture() {
        surfaces.lay(owner, plot, SPEC, Surface.GROUND, "clay");
        verifyLaid(Surface.GROUND, 1);

        pictureWritten = false;
        surfaces.lay(owner, plot, SPEC, Surface.GROUND, "clay");
        verifyLaid(Surface.GROUND, 1);
        assertThat(photographed.toString()).isEqualTo(plot + "" + plot);
    }

    @Test
    @DisplayName("a name the world does not offer, and one the owner has not unlocked, lay nothing")
    void unknownAndLockedLayNothing() {
        surfaces.lay(owner, plot, SPEC, Surface.FLOOR, "marble");
        Mockito.when(owning.mayUse(Mockito.any(), Mockito.any())).thenReturn(false);
        surfaces.lay(owner, plot, SPEC, Surface.FLOOR, "oak");

        verifyLaid(Surface.FLOOR, 0);
    }

    private void verifyLaid(Surface surface, int times) {
        Mockito.verify(operations, Mockito.times(times))
                .setSurface(
                        Mockito.eq(plot),
                        Mockito.eq(SPEC),
                        Mockito.eq(surface),
                        Mockito.anyList(),
                        Mockito.anyInt(),
                        Mockito.any(),
                        Mockito.any());
    }
}
