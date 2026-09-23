package com.uxplima.plots.adapter.outbound.work;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.World;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.slf4j.helpers.NOPLogger;

/**
 * A piece of a merged build's picture is taken of, and put back over, exactly its own rectangle.
 *
 * <p>The road a merge opened is in no plot's square, so a picture of a plot never held it. The picture of a
 * whole build is a set of rectangles, and the road is one of them.
 */
final class PiecePictureTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    /** The road between plot nought and the plot east of it, one block high to keep the walk short. */
    private static final PlotBounds ROAD = new PlotBounds(8, 0, 9, 7);

    private final DirectScheduler scheduler = new DirectScheduler();
    private final PlotId plot = PlotId.of("creative", 0, 0);

    private World world;
    private PlotOperations operations;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        // As low as the world's layers go, and a few blocks above its ground, so the walk is short.
        // Sending a chunk again is a packet, which MockBukkit does not implement and reports as a skipped test.
        // A biome change asks for it once its walk is done, so the world here says it was sent.
        org.mockbukkit.mockbukkit.world.WorldMock made =
                new org.mockbukkit.mockbukkit.world.WorldMock(
                        Material.AIR, SPEC.layers().bottomY(), SPEC.layers().walkableY() + 8, 0) {
                    @Override
                    @SuppressWarnings("deprecation")
                    public boolean refreshChunk(int chunkX, int chunkZ) {
                        return true;
                    }
                };
        made.setName("creative");
        server.addWorld(made);
        world = made;
        scheduler.holdDelayedWork = true;
        PlotWorkQueue queue = new PlotWorkQueue(scheduler, () -> 4096, () -> true, held -> {}, NOPLogger.NOP_LOGGER);
        operations = new PlotOperations(server, queue, scheduler);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("what stood on the road comes back, and the plot beside it is not written")
    void theRoadComesBack() {
        int y = SPEC.layers().walkableY() + 3;
        world.getBlockAt(8, y, 3).setType(Material.GOLD_BLOCK);
        List<BlockSnapshot> taken = new ArrayList<>();
        operations.snapshotOf(plot, ROAD, SPEC, taken::add, done -> {});
        drain();
        assertThat(taken).hasSize(1);
        assertThat(taken.get(0).bounds()).isEqualTo(ROAD);

        world.getBlockAt(8, y, 3).setType(Material.AIR);
        world.getBlockAt(5, y, 3).setType(Material.DIAMOND_BLOCK);
        operations.restore(plot, SPEC, taken.get(0), done -> {});
        drain();

        assertThat(world.getBlockAt(8, y, 3).getType())
                .describedAs("the block built across the road is back")
                .isEqualTo(Material.GOLD_BLOCK);
        assertThat(world.getBlockAt(5, y, 3).getType())
                .describedAs("the plot beside the road is outside the piece and left as it is")
                .isEqualTo(Material.DIAMOND_BLOCK);
    }

    @Test
    @DisplayName("a wall laid on a merge goes round the whole build and never across the road it opened")
    void aWallGoesRoundAMerge() {
        int ground = SPEC.layers().topY();

        operations.setSurface(
                plot,
                SPEC,
                com.uxplima.plots.domain.world.Surface.WALL,
                List.of("STONE_BRICKS"),
                1,
                List.of(plot.coordinates(), new com.uxplima.plots.domain.PlotCoordinates(1, 0)),
                done -> {});
        drain();

        assertThat(world.getBlockAt(0, ground, 3).getType()).isEqualTo(Material.STONE_BRICKS);
        assertThat(world.getBlockAt(17, ground, 3).getType())
                .describedAs("the far square's outer edge, reached from the near one")
                .isEqualTo(Material.STONE_BRICKS);
        assertThat(world.getBlockAt(8, ground, 0).getType())
                .describedAs("the road's end is the build's edge")
                .isEqualTo(Material.STONE_BRICKS);
        assertThat(world.getBlockAt(7, ground, 3).getType())
                .describedAs("no wall where the squares face each other across the opened road")
                .isNotEqualTo(Material.STONE_BRICKS);
    }

    @Test
    @DisplayName("a biome set on a merge covers the far square and the road, not the square underfoot alone")
    void aBiomeCoversAMerge() {

        operations.setBiome(
                plot,
                SPEC,
                "DESERT",
                List.of(plot.coordinates(), new com.uxplima.plots.domain.PlotCoordinates(1, 0)),
                done -> {});
        drain();
        // A biome is kept per cell of four heights and written at the bottom of each; MockBukkit keeps it per
        // block, so it is read back at a height a cell starts on.
        int cell = world.getMinHeight();

        assertThat(world.getBiome(3, cell, 3).getKey().toString()).isEqualTo("minecraft:desert");
        assertThat(world.getBiome(8, cell, 3).getKey().toString())
                .describedAs("the road the merge opened")
                .isEqualTo("minecraft:desert");
        assertThat(world.getBiome(14, cell, 3).getKey().toString())
                .describedAs("the far square")
                .isEqualTo("minecraft:desert");
    }

    private void drain() {
        for (int turn = 0; turn < 10_000 && !scheduler.delayed.isEmpty(); turn++) {
            scheduler.letDelayedWorkGo();
        }
    }
}
