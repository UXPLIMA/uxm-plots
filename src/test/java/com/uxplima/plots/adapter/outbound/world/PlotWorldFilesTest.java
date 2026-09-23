package com.uxplima.plots.adapter.outbound.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.world.BlockPattern;
import com.uxplima.plots.domain.world.PlotPrice;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.Surface;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A world file is written by an operator on a live server, so the cases that matter are the ones where they
 * got it wrong. Every one of them has to cost that world and nothing else, and every one has to say which
 * file and what is wrong with it.
 */
final class PlotWorldFilesTest {

    private final List<String> problems = new ArrayList<>();

    @Test
    @DisplayName("a world is read out of the file that is named after it")
    void aWorldIsReadFromItsFileName(@TempDir Path folder) throws IOException {
        write(folder, "creative.conf", """
                plot-size = 32
                road-size = 4
                bottom-y = -64
                layers = ["bedrock 1", "stone 3", "grass_block 1"]
                walls { body = "smooth_stone", unclaimed-top = "stone_slab", claimed-top = "brick_slab" }
                road-material = "smooth_stone_slab"
                biome = "plains"
                max-plots-per-player = 5
                """);

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        assertThat(problems).isEmpty();
        assertThat(files.count()).isEqualTo(1);
        PlotWorldSpec world = files.find("creative").orElseThrow();
        assertThat(world.world()).isEqualTo("creative");
        assertThat(world.grid().plotSize()).isEqualTo(32);
        assertThat(world.grid().roadSize()).isEqualTo(4);
        assertThat(world.layers().height()).isEqualTo(5);
        assertThat(world.layers().surfaceMaterial()).isEqualTo("grass_block");
        assertThat(world.walls().body()).isEqualTo("smooth_stone");
        assertThat(world.maxPlotsPerPlayer()).isEqualTo(5);
        assertThat(world.hasOwnLimit()).isTrue();
    }

    @Test
    @DisplayName("a file that names nothing still reads, because every value has a default")
    void anEmptyFileStillReads(@TempDir Path folder) throws IOException {
        write(folder, "plots.conf", "\n");

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        assertThat(problems).isEmpty();
        PlotWorldSpec world = files.find("plots").orElseThrow();
        assertThat(world.grid().plotSize()).isPositive();
        assertThat(world.layers().bands()).isNotEmpty();
        assertThat(world.hasOwnLimit()).isFalse();
        assertThat(world.createWorld())
                .describedAs("a file written before the switch existed must not start creating worlds on its own")
                .isFalse();
    }

    @Test
    @DisplayName("a file asks for its world to be created, and the shipped one does")
    void aFileAsksForItsWorld(@TempDir Path folder) throws IOException {
        write(folder, "asked.conf", "create-world = true\n");
        Files.copy(Path.of("src", "main", "resources", "worlds", "creative.conf"), folder.resolve("creative.conf"));

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        assertThat(problems).isEmpty();
        assertThat(files.find("asked").orElseThrow().createWorld()).isTrue();
        assertThat(files.find("creative").orElseThrow().createWorld())
                .describedAs("a bare install has the file and nothing in bukkit.yml, so the shipped world asks")
                .isTrue();
    }

    @Test
    @DisplayName("each world starts its plots behind the gate it names, and open when it names none")
    void eachworldHasItsOwnGate(@TempDir Path folder) throws IOException {
        write(folder, "staff.conf", "visit-policy = \"closed\"\n");
        write(folder, "creative.conf", "plot-size = 32\n");

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        // Requirement one: nothing about a world is global. Two worlds on one server, two answers, and
        // neither of them read off a setting somewhere else.
        assertThat(problems).isEmpty();
        assertThat(files.find("staff").orElseThrow().visitPolicy()).isEqualTo(VisitPolicy.CLOSED);
        assertThat(files.find("creative").orElseThrow().visitPolicy())
                .describedAs("a world that says nothing lets people in, which is what a plot world is for")
                .isEqualTo(VisitPolicy.OPEN);
    }

    @Test
    @DisplayName("a gate we do not know costs the setting, never the world")
    void abadGateCostsTheSetting(@TempDir Path folder) throws IOException {
        write(folder, "creative.conf", "visit-policy = \"private\"\n");

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        // One misspelt word must never take a server's plots away, and the operator has to be told which
        // file it is in.
        assertThat(files.find("creative").orElseThrow().visitPolicy()).isEqualTo(VisitPolicy.OPEN);
        assertThat(problems).anyMatch(said -> said.contains("creative.conf") && said.contains("private"));
    }

    @Test
    @DisplayName("a layer written the wrong way costs that world and says which file and which line")
    void abadLayerCostsOneWorld(@TempDir Path folder) throws IOException {
        write(folder, "good.conf", "plot-size = 16\n");
        write(folder, "broken.conf", """
                layers = ["dirt"]
                """);

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        assertThat(files.find("good")).isPresent();
        assertThat(files.find("broken")).isEmpty();
        assertThat(problems).hasSize(1);
        assertThat(problems.get(0)).contains("broken.conf").contains("dirt");
    }

    @Test
    @DisplayName("a depth that is not a number is refused by name rather than read as zero")
    void adepthMustBeANumber(@TempDir Path folder) throws IOException {
        write(folder, "broken.conf", """
                layers = ["dirt deep"]
                """);

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        assertThat(files.all()).isEmpty();
        assertThat(problems.get(0)).contains("not a number");
    }

    @Test
    @DisplayName("a plot narrower than a block costs that world rather than the server")
    void animpossibleGridCostsOneWorld(@TempDir Path folder) throws IOException {
        write(folder, "broken.conf", "plot-size = 0\n");

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        assertThat(files.all()).isEmpty();
        assertThat(problems.get(0)).contains("broken.conf");
    }

    @Test
    @DisplayName("a folder that is not there is no worlds rather than an error")
    void amissingFolderIsNoWorlds(@TempDir Path folder) {
        PlotWorldFiles files = new PlotWorldFiles(folder.resolve("nothing"), problems::add);

        assertThat(files.all()).isEmpty();
        assertThat(problems).isEmpty();
    }

    @Test
    @DisplayName("anything that is not a conf file is left alone")
    void onlyConfFilesAreRead(@TempDir Path folder) throws IOException {
        write(folder, "creative.conf", "plot-size = 16\n");
        write(folder, "creative.conf.bak", "plot-size = 999\n");
        write(folder, "notes.txt", "hello\n");

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        assertThat(files.count()).isEqualTo(1);
        assertThat(files.find("creative").orElseThrow().grid().plotSize()).isEqualTo(16);
    }

    @Test
    @DisplayName("a reload replaces the whole snapshot, so a world an operator deleted is gone")
    void areloadReplacesEverything(@TempDir Path folder) throws IOException {
        write(folder, "one.conf", "plot-size = 16\n");
        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);
        assertThat(files.find("one")).isPresent();

        Files.delete(folder.resolve("one.conf"));
        write(folder, "two.conf", "plot-size = 48\n");
        files.reload();

        assertThat(files.find("one")).isEmpty();
        assertThat(files.find("two").orElseThrow().grid().plotSize()).isEqualTo(48);
    }

    @Test
    @DisplayName("the order is stable, so a menu and a log read the same way twice")
    void theOrderIsStable(@TempDir Path folder) throws IOException {
        write(folder, "zebra.conf", "plot-size = 16\n");
        write(folder, "apple.conf", "plot-size = 16\n");

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        assertThat(files.all()).extracting(PlotWorldSpec::world).containsExactly("apple", "zebra");
    }

    @Test
    @DisplayName("a geometric curve that would fall costs the shape and not the world, and says so")
    void afallingCurveIsFlattened(@TempDir Path folder) throws IOException {
        // One word. The shipped file writes step = 0.0 beside a flat curve, so an operator who charges a
        // hundred and changes the curve has written a world that gives away everything after one claim.
        write(folder, "creative.conf", """
                plot-size = 32
                road-size = 4
                bottom-y = -64
                layers = ["bedrock 1", "stone 3", "grass_block 1"]
                price { first = 100.0, step = 0.0, curve = "geometric" }
                """);

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        assertThat(files.count())
                .describedAs("one word in one file must never cost an operator their world")
                .isEqualTo(1);
        assertThat(problems)
                .describedAs("and they have to be told, or they see a world that loads and a price block"
                        + " that looks filled in and nobody paying for anything")
                .hasSize(1);
        assertThat(problems.getFirst()).contains("cheaper than it");

        PlotWorldSpec world = files.find("creative").orElseThrow();
        assertThat(world.price().curve()).isEqualTo(PlotPrice.Curve.FLAT);
        assertThat(world.price().forNumber(0)).isEqualByComparingTo("100");
        assertThat(world.price().forNumber(5))
                .describedAs("flat and the whole price, because the safe direction here is charging")
                .isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("a pattern part naming a block the server does not have is left out and named, and the rest stays")
    void aMisspeltBlockIsLeftOut(@TempDir Path folder) throws IOException {
        write(folder, "creative.conf", """
                patterns {
                  floor {
                    marble {
                      materials = [
                        { material = "quartz_blok", weight = 1 }
                        { material = "smooth_quartz", weight = 1 }
                      ]
                    }
                  }
                }
                """);

        PlotWorldFiles files = new PlotWorldFiles(folder, problems::add);

        assertThat(problems)
                .singleElement()
                .asString()
                .contains("creative.conf")
                .contains("quartz_blok")
                .contains("marble");
        assertThat(files.find("creative").orElseThrow().patternsFor(Surface.FLOOR))
                .singleElement()
                .satisfies(marble -> assertThat(marble.parts())
                        .extracting(BlockPattern.Weighted::material)
                        .containsExactly("smooth_quartz"));
    }

    private static void write(Path folder, String name, String text) throws IOException {
        Files.createDirectories(folder);
        Files.writeString(folder.resolve(name), text);
    }
}
