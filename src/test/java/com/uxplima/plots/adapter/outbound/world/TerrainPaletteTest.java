package com.uxplima.plots.adapter.outbound.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

import org.bukkit.Material;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import com.uxplima.plots.domain.world.PlotTerrain;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.Mockito;

/**
 * The world the generator writes is the world a reset restores, block for block.
 *
 * <p>A reset asks the domain's terrain what belongs at each position. The generator asks a palette that sampled
 * three columns of one plot at boot and reads arrays from then on, because asking the terrain per block is tens of
 * millions of lookups on a pre generation run. The two only agree while every plot, wall, road and crossing is
 * built the way the sampled ones are, and nothing but this test says so: a crossing given its own material, or a
 * wall sampled on the wrong side, would generate a world a reset then rewrites.
 */
final class TerrainPaletteTest {

    private final Map<String, Material> resolved = new HashMap<>();

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("every block of several plots, their walls, roads and crossings matches the terrain, claimed or not")
    void thePaletteIsTheTerrain() {
        for (PlotWorldSpec spec : List.of(Worlds.of("creative"), Worlds.small("creative"))) {
            PlotTerrain terrain = new PlotTerrain(spec);
            TerrainPalette palette = TerrainPalette.of(terrain);
            List<String> differ = new ArrayList<>();
            for (int x = -45; x <= 80; x++) {
                for (int z = -45; z <= 80; z++) {
                    for (int y = palette.bottomY() - 1; y <= palette.topY() + 1; y++) {
                        for (boolean claimed : new boolean[] {false, true}) {
                            Material expected = materialOf(terrain.materialAt(x, y, z, claimed));
                            if (palette.materialAt(x, y, z, claimed) != expected) {
                                differ.add(x + "," + y + "," + z + (claimed ? " claimed" : ""));
                            }
                        }
                    }
                }
            }
            assertThat(differ)
                    .describedAs(
                            "positions where the generator and a reset disagree, in a world of plot %d road %d",
                            spec.grid().plotSize(), spec.grid().roadSize())
                    .isEmpty();
        }
    }

    @Test
    @DisplayName("a material the server has no block for is refused at boot, by name")
    void anUnknownBlockIsRefused() {
        PlotWorldSpec free = Worlds.of("creative");
        PlotWorldSpec wrong = new PlotWorldSpec(
                free.world(),
                free.grid(),
                free.layers(),
                free.walls(),
                "cobbelstone",
                free.biome(),
                free.maxPlotsPerPlayer(),
                free.flagDefaults(),
                free.lockedFlags(),
                free.entities(),
                free.price(),
                free.starterTemplate(),
                free.gameMode(),
                free.pregen(),
                free.guardEdits(),
                free.visitPolicy(),
                free.patterns(),
                free.biomes(),
                false);

        assertThatThrownBy(() -> TerrainPalette.of(new PlotTerrain(wrong)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cobbelstone");
    }

    @Test
    @DisplayName("a generated chunk holds exactly the palette's blocks and nothing else")
    void aChunkIsThePalette() {
        TerrainPalette palette = TerrainPalette.of(new PlotTerrain(Worlds.small("creative")));
        PlotChunkGenerator generator = new PlotChunkGenerator(palette, Mockito.mock(BiomeProvider.class));
        ChunkGenerator.ChunkData chunk = Mockito.mock(ChunkGenerator.ChunkData.class);
        Mockito.when(chunk.getMinHeight()).thenReturn(-64);
        Mockito.when(chunk.getMaxHeight()).thenReturn(320);
        Map<String, Material> written = new HashMap<>();
        Mockito.doAnswer(call -> {
                    written.put(
                            call.getArgument(0) + "," + call.getArgument(1) + "," + call.getArgument(2),
                            call.getArgument(3));
                    return null;
                })
                .when(chunk)
                .setBlock(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt(), Mockito.any(Material.class));

        generator.generateSurface(Mockito.mock(WorldInfo.class), new Random(1L), -1, 2, chunk);

        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int y = -64; y < 320; y++) {
                    Material expected = palette.materialAt(-16 + localX, y, 32 + localZ, false);
                    Material wrote = written.getOrDefault(localX + "," + y + "," + localZ, Material.AIR);
                    assertThat(wrote).describedAs("%d,%d,%d", localX, y, localZ).isEqualTo(expected);
                }
            }
        }
    }

    private Material materialOf(Optional<String> name) {
        return name.map(one ->
                        resolved.computeIfAbsent(one, key -> Objects.requireNonNull(Material.matchMaterial(key), key)))
                .orElse(Material.AIR);
    }
}
