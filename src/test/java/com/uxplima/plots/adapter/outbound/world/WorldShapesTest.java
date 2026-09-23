package com.uxplima.plots.adapter.outbound.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.PlotGrid;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A world that is already in the ground keeps the shape it was generated with.
 *
 * <p>The grid is written into chunks the moment a world is made. Changing it later does not move a single
 * block: it moves where this plugin thinks the plots are, so every boundary comes off the walls that mark
 * it, every road ends up inside somebody's plot, and every claim in the database names ground that is no
 * longer the ground it named. Every plugin in this market writes that warning into its configuration file
 * and then does it anyway.
 */
final class WorldShapesTest {

    @TempDir
    Path container;

    private final List<String> said = new ArrayList<>();

    private WorldShapes shapes;

    @BeforeEach
    void setUp() {
        shapes = new WorldShapes(container::resolve, said::add);
    }

    @Test
    @DisplayName("a world that has never been generated may say anything, because nothing is in the ground")
    void anUngeneratedWorldIsFree() {
        PlotWorldSpec creative = Worlds.small("creative");

        assertThat(shapes.settle(creative)).isEqualTo(creative);
        assertThat(container.resolve("creative")).doesNotExist();
        assertThat(said).isEmpty();
    }

    @Test
    @DisplayName("a world seen standing for the first time has its shape written down")
    void thefirstSightSettlesIt() throws IOException {
        generated("creative");
        PlotWorldSpec creative = Worlds.small("creative");

        assertThat(shapes.settle(creative))
                .describedAs("a server that has been running for a year settles on what it has been running"
                        + " on, so this first pass changes nothing")
                .isEqualTo(creative);

        Path record = container.resolve("creative").resolve(WorldShapes.FILE);
        assertThat(record).exists();
        assertThat(Files.readString(record, StandardCharsets.UTF_8))
                .contains("plot-size")
                .contains("road-size")
                .describedAs("the note says not to edit it, because it is not a setting")
                .contains("Do not edit it");
        assertThat(said).isEmpty();
    }

    @Test
    @DisplayName("the plot size cannot change under a world that is already standing")
    void aSizeChangeIsRefused() throws IOException {
        generated("creative");
        shapes.settle(Worlds.small("creative"));
        said.clear();

        PlotWorldSpec wider = Worlds.of("creative", PlotGrid.of(64, 2));

        PlotWorldSpec running = shapes.settle(wider);

        assertThat(running.grid().plotSize())
                .describedAs("the walls, the roads and every claim are already in the ground where the old"
                        + " number put them, so the old number is the one that is true")
                .isEqualTo(8);
        assertThat(said).hasSize(1);
        assertThat(said.getFirst())
                .contains("creative")
                .describedAs("it names the line to put back, because 'this world does not match' sends an"
                        + " operator through eight settings")
                .contains("plot-size")
                .contains("needs a new world");
    }

    @Test
    @DisplayName("everything that is not in the ground still comes off the file")
    void therestOfTheFileStillCounts() throws IOException {
        generated("creative");
        shapes.settle(Worlds.small("creative"));

        PlotWorldSpec edited = new PlotWorldSpec(
                "creative",
                PlotGrid.of(64, 2),
                Worlds.small("creative").layers(),
                Worlds.small("creative").walls(),
                Worlds.small("creative").roadMaterial(),
                Worlds.small("creative").biome(),
                7,
                java.util.Map.of(),
                java.util.Set.of(),
                com.uxplima.plots.domain.world.EntityLimits.none(),
                com.uxplima.plots.domain.world.PlotPrice.FREE,
                "starter",
                com.uxplima.plots.domain.world.ForcedGameMode.NONE,
                com.uxplima.plots.domain.world.PregenPlan.OFF,
                true,
                com.uxplima.plots.domain.VisitPolicy.OPEN,
                java.util.Map.of(),
                java.util.List.of(),
                false);

        PlotWorldSpec running = shapes.settle(edited);

        assertThat(running.grid().plotSize()).isEqualTo(8);
        assertThat(running.maxPlotsPerPlayer())
                .describedAs("a plot limit is not in the ground, so it may change on a world that is")
                .isEqualTo(7);
        assertThat(running.starter()).hasValue("starter");
    }

    @Test
    @DisplayName("a world whose file still agrees says nothing at all")
    void agreementIsSilent() throws IOException {
        generated("creative");
        shapes.settle(Worlds.small("creative"));
        said.clear();

        assertThat(shapes.settle(Worlds.small("creative"))).isEqualTo(Worlds.small("creative"));
        assertThat(said).isEmpty();
    }

    @Test
    @DisplayName("a record that cannot be read is never written over, because it may be the only note there is")
    void anUnreadableRecordIsNotOverwritten() throws IOException {
        generated("creative");
        Path record = container.resolve("creative").resolve(WorldShapes.FILE);
        Files.writeString(record, "plot-size = { this is not a number }\n", StandardCharsets.UTF_8);

        shapes.settle(Worlds.of("creative", PlotGrid.of(64, 2)));

        assertThat(Files.readString(record, StandardCharsets.UTF_8))
                .describedAs("writing today's numbers over a note we could not read would settle the very"
                        + " change this class exists to refuse")
                .contains("this is not a number");
        assertThat(said).isNotEmpty();
    }

    @Test
    @DisplayName("every part of the shape is refused, and each is named on its own")
    void everyPartIsRefused() throws IOException {
        generated("creative");
        shapes.settle(Worlds.small("creative"));
        said.clear();

        PlotWorldSpec sameGridOtherGround = Worlds.small("creative")
                .withShape(new PlotWorldSpec.Shape(
                        PlotGrid.of(8, 2),
                        Worlds.small("creative").layers(),
                        new com.uxplima.plots.domain.world.PlotWalls("OBSIDIAN", "STONE_SLAB", "BRICK_SLAB"),
                        "DIAMOND_BLOCK",
                        "DESERT"));

        shapes.settle(sameGridOtherGround);

        assertThat(said).hasSize(1);
        assertThat(said.getFirst())
                .describedAs("a wall and a road are generated blocks just as much as the grid is, so a"
                        + " change to either is the same refusal")
                .contains("walls")
                .contains("road-material")
                .contains("biome");
    }

    /** Make the world's folder, which is what "this world is in the ground" means on a disk. */
    private void generated(String world) throws IOException {
        Files.createDirectories(container.resolve(world));
    }
}
