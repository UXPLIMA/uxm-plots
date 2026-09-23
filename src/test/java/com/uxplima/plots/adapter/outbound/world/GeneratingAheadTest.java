package com.uxplima.plots.adapter.outbound.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.WorldInfo;

import com.uxplima.uxmlib.scheduler.Scheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

/**
 * Generating a world ahead asks the region that owns each chunk, and a plot world has one biome everywhere.
 *
 * <p>Under region threading only the thread that owns a chunk may ask for it, so the request is scheduled on the
 * region of the chunk's middle. A request that failed has a reason, and the operator reads it with the world and
 * the chunk. A world that is not loaded yet is skipped in silence, because the next pass will find it.
 */
final class GeneratingAheadTest {

    private final List<String> problems = new ArrayList<>();
    private final Server server = Mockito.mock(Server.class);
    private final Scheduler scheduler = Mockito.mock(Scheduler.class);
    private final World world = Mockito.mock(World.class);

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        Mockito.when(world.getName()).thenReturn("creative");
        Mockito.when(server.getWorld("creative")).thenReturn(world);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a chunk is asked for on the region that owns its middle, and a failure is said with where it was")
    void aChunkIsAskedOnItsRegion() {
        Mockito.when(world.getChunkAtAsync(3, -2, true))
                .thenReturn(CompletableFuture.<Chunk>failedFuture(new IllegalStateException("disk full")));
        AsyncChunks chunks = new AsyncChunks(server, scheduler, problems::add);

        chunks.generate("creative", 3, -2);

        ArgumentCaptor<Location> where = ArgumentCaptor.forClass(Location.class);
        ArgumentCaptor<Runnable> asked = ArgumentCaptor.forClass(Runnable.class);
        Mockito.verify(scheduler).region(where.capture(), asked.capture());
        assertThat(where.getValue().getBlockX()).isEqualTo(3 * 16 + 8);
        assertThat(where.getValue().getBlockZ()).isEqualTo(-2 * 16 + 8);
        Mockito.verify(world, Mockito.never())
                .getChunkAtAsync(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean());
        asked.getValue().run();
        assertThat(problems).singleElement().asString().contains("3, -2").contains("creative");
    }

    @Test
    @DisplayName("a world the server has not loaded is skipped in silence")
    void anUnloadedWorldIsSkipped() {
        new AsyncChunks(server, scheduler, problems::add).generate("nether", 0, 0);

        Mockito.verifyNoInteractions(scheduler);
        assertThat(problems).isEmpty();
    }

    @Test
    @DisplayName("a plot world answers one biome everywhere, named with or without its namespace")
    void oneBiomeEverywhere() {
        SingleBiomeProvider plains = SingleBiomeProvider.of("plains");
        WorldInfo info = Mockito.mock(WorldInfo.class);

        assertThat(plains.getBiome(info, 0, 64, 0)).isEqualTo(Biome.PLAINS);
        assertThat(plains.getBiome(info, -9000, -60, 12000)).isEqualTo(Biome.PLAINS);
        assertThat(plains.getBiomes(info)).containsExactly(Biome.PLAINS);
        assertThat(SingleBiomeProvider.of("minecraft:desert").getBiome(info, 1, 1, 1))
                .isEqualTo(Biome.DESERT);
    }

    @Test
    @DisplayName("a biome the server does not have is refused at boot, by name")
    void anUnknownBiomeIsRefused() {
        assertThatThrownBy(() -> SingleBiomeProvider.of("plainz"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("plainz");
    }
}
