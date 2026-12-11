package com.uxplima.plots.adapter.inbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.uxplima.plots.adapter.outbound.world.DesignFiles;
import com.uxplima.plots.adapter.outbound.world.PlotWorldFiles;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.WorldDesign;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The designs the plugin ships, each with the world file {@code /uxmplots design world} writes for it.
 *
 * <p>A design drawn for one grid and a world file written for another would come up with plain roads and a
 * line in the console, on the first world an operator ever makes from it. So every shipped design is read
 * here, its world file written the way the command writes it, and that file read back as a world.
 */
final class ShippedDesignsTest {

    /** The grid each shipped design is drawn for. */
    private static final Map<String, DesignFiles.Grid> SHIPPED = Map.of(
            "classic", new DesignFiles.Grid(64, 7),
            "castle", new DesignFiles.Grid(48, 32),
            "floating", new DesignFiles.Grid(64, 48),
            "sea", new DesignFiles.Grid(64, 40),
            "city", new DesignFiles.Grid(64, 29));

    @TempDir
    Path folder;

    @Test
    void everyShippedDesignIsForTheGridItsWorldFileHas() throws IOException {
        Path designs = folder.resolve(DesignFiles.FOLDER);
        Path worlds = folder.resolve("worlds");
        Files.createDirectories(designs);
        Files.createDirectories(worlds);
        DesignFiles files = new DesignFiles(designs);
        for (Map.Entry<String, DesignFiles.Grid> shipped : SHIPPED.entrySet()) {
            String name = shipped.getKey();
            copy("/designs/" + name + DesignFiles.SUFFIX, designs.resolve(name + DesignFiles.SUFFIX));
            DesignFiles.Grid grid = files.grid(name);
            assertEquals(shipped.getValue(), grid, name);
            Files.writeString(worlds.resolve(name + ".conf"), DesignDesk.worldFile(name, grid), StandardCharsets.UTF_8);
        }
        List<String> problems = new ArrayList<>();
        // The design's blocks need a server to read; its grid does not, and the grid is what a world refuses.
        PlotWorldFiles read = new PlotWorldFiles(worlds, problems::add, PlotWorldFiles.Settling.asWritten(), name -> {
            DesignFiles.Grid grid = files.grid(name);
            int corner = grid.roadSize() / 2;
            return WorldDesign.builder(name, grid.plotSize(), grid.roadSize(), corner, corner, 0, 1)
                    .build();
        });
        assertEquals(List.of(), problems);
        for (Map.Entry<String, DesignFiles.Grid> shipped : SHIPPED.entrySet()) {
            PlotWorldSpec world = read.find(shipped.getKey()).orElseThrow();
            assertEquals(shipped.getValue().plotSize(), world.grid().plotSize(), shipped.getKey());
            assertEquals(shipped.getValue().roadSize(), world.grid().roadSize(), shipped.getKey());
            assertEquals(shipped.getKey(), world.design().name());
            assertTrue(world.createWorld(), shipped.getKey());
        }
    }

    @Test
    void anOperatorsOwnDesignGetsTheShippedWorldWithItsGrid() throws IOException {
        String text = DesignDesk.worldFile("harbour", new DesignFiles.Grid(40, 12));
        assertTrue(text.contains("called \"harbour\""));
        assertTrue(text.contains("\nplot-size = 40\n"));
        assertTrue(text.contains("\nroad-size = 12\n"));
        assertTrue(text.contains("\ndesign = \"harbour\"\n"));
        assertTrue(text.contains("\ncreate-world = true\n"));
    }

    @Test
    void theFloatingIslandsHangInTheSky() throws IOException {
        String text = DesignDesk.worldFile("floating", new DesignFiles.Grid(64, 48));
        assertTrue(text.contains("\nbottom-y = 80\n"));
    }

    private static void copy(String resource, Path to) throws IOException {
        try (InputStream in = ShippedDesignsTest.class.getResourceAsStream(resource)) {
            assertNotNull(in, resource);
            Files.copy(in, to);
        }
    }
}
