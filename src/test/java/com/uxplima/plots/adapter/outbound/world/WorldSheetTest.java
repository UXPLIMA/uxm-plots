package com.uxplima.plots.adapter.outbound.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The world editor's pen: one line changes and the rest of the file is still there afterwards.
 *
 * <p>A world file holds far more than the nine settings the editor has buttons for. The flag defaults are
 * what a plot may do before anybody touches it, the locked flags are the rules the whole world has to
 * follow, and the per type entity caps are what keeps a farm from being a lag machine. None of them is on
 * the window, and an editor that rebuilt the file from what it knows would take all of them away in one
 * click, on a file that still parses.
 */
final class WorldSheetTest {

    @TempDir
    Path folder;

    private final List<String> said = new ArrayList<>();

    private WorldSheet sheet;

    private static final String WRITTEN = """
            # The beginners' world. The plots are small on purpose: people move to builders when they outgrow it.
            plot-size = 32
            road-size = 4
            max-plots-per-player = 2

            price {
              first = 1000
              step = 500
              curve = "linear"
            }

            flags {
              pvp = false
              explosions = false
            }

            locked-flags = ["pvp"]

            entities {
              default = 40
              total = 200
              per-type {
                ARMOR_STAND = 8
              }
            }

            something-a-later-release-adds = true
            """;

    @BeforeEach
    void setUp() throws IOException {
        Files.writeString(folder.resolve("creative.conf"), WRITTEN, StandardCharsets.UTF_8);
        sheet = new WorldSheet(folder, said::add);
    }

    @Test
    @DisplayName("the line it writes is the line that changes")
    void itWritesTheLine() throws IOException {
        assertThat(sheet.write("creative", List.of("max-plots-per-player"), 5L)).isTrue();

        assertThat(read()).contains("5");
        assertThat(said).isEmpty();
    }

    @Test
    @DisplayName("a nested line is written where it belongs")
    void itWritesANestedLine() throws IOException {
        assertThat(sheet.write("creative", List.of("price", "first"), 2500.0d)).isTrue();

        assertThat(read()).contains("2500").contains("step");
    }

    @Test
    @DisplayName("the flags, the locks and the per type caps all survive a write")
    void whatTheWindowDoesNotShowSurvives() throws IOException {
        sheet.write("creative", List.of("max-plots-per-player"), 5L);

        String after = read();
        assertThat(after)
                .describedAs("none of these is on the window, so an editor that rebuilt the file would take"
                        + " every one of them away and the operator would find out when somebody blew a"
                        + " plot up")
                .contains("explosions")
                .contains("locked-flags")
                .contains("ARMOR_STAND")
                .contains("something-a-later-release-adds");
    }

    @Test
    @DisplayName("the operator's own note survives a write")
    void thecommentSurvives() throws IOException {
        sheet.write("creative", List.of("max-plots-per-player"), 5L);

        assertThat(read()).contains("people move to builders when they outgrow it");
    }

    @Test
    @DisplayName("there is no world to write, so nothing is written and the console is told")
    void itRefusesAWorldThatIsNotThere() {
        assertThat(sheet.write("builders", List.of("max-plots-per-player"), 5L)).isFalse();
        assertThat(said).hasSize(1).first(InstanceOfAssertFactories.STRING).contains("builders.conf");
    }

    @Test
    @DisplayName("a name that could reach outside the folder writes nothing")
    void itRefusesANameThatClimbsOut() {
        assertThat(sheet.write("../config", List.of("plot-size"), 1L)).isFalse();
        assertThat(sheet.has("../config")).isFalse();
        assertThat(said).isNotEmpty();
    }

    @Test
    @DisplayName("there is no way to delete a world from here, and that is the point")
    void thereIsNoDelete() {
        List<String> deleting = new ArrayList<>();
        for (java.lang.reflect.Method method : WorldSheet.class.getDeclaredMethods()) {
            if (method.getName().contains("delete") || method.getName().contains("remove")) {
                deleting.add(method.getName());
            }
        }

        assertThat(deleting)
                .describedAs("deleting a world's file would not delete the world: it would make the plugin"
                        + " forget a world still on the disk with everybody's builds in it, while every"
                        + " claim in the database went on naming it. That is not a thing to put one click"
                        + " away")
                .isEmpty();
    }

    private String read() throws IOException {
        return Files.readString(folder.resolve("creative.conf"), StandardCharsets.UTF_8);
    }
}
