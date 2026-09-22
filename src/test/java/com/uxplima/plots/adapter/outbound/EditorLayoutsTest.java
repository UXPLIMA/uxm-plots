package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

import org.bukkit.Material;

import com.uxplima.uxmlib.menu.EntityEditorLayout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

/**
 * An editor is a window, and a window of ours is a file an operator can rewrite.
 *
 * <p>What matters here is what happens when they write it wrong. An operator moves a button, shrinks the
 * window and leaves the delete button outside it, and the answer has to be the shipped shape and a line in
 * the console: a plugin that refuses to load over a slot number is a plugin an operator cannot experiment
 * with, and one that loads a window with a button nobody can click is worse.
 */
final class EditorLayoutsTest {

    @TempDir
    Path dataFolder;

    private final List<String> said = new ArrayList<>();

    private static final EntityEditorLayout SHIPPED = new EntityEditorLayout(
            5,
            List.of(10, 11, 12),
            40,
            OptionalInt.of(44),
            Material.ARROW,
            Material.BARRIER,
            Material.BLACK_STAINED_GLASS_PANE);

    private EditorLayouts layouts;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        layouts = new EditorLayouts(dataFolder, said::add);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("no file means the shape that ships")
    void noFileMeansTheShipped() {
        assertThat(layouts.read("contest", SHIPPED).layout()).isEqualTo(SHIPPED);
        assertThat(said).isEmpty();
    }

    @Test
    @DisplayName("the operator's file decides the shape")
    void theFileDecides() throws IOException {
        write("""
              rows = 3
              property-slots = [1, 2]
              back-slot = 18
              delete-slot = 26
              back-icon = FEATHER
              delete-icon = LAVA_BUCKET
              filler = GRAY_STAINED_GLASS_PANE
              """);

        EntityEditorLayout read = layouts.read("contest", SHIPPED).layout();

        assertThat(read.rows()).isEqualTo(3);
        assertThat(read.propertySlots()).containsExactly(1, 2);
        assertThat(read.backSlot()).isEqualTo(18);
        assertThat(read.deleteSlot()).hasValue(26);
        assertThat(read.backIcon()).isEqualTo(Material.FEATHER);
        assertThat(read.deleteIcon()).isEqualTo(Material.LAVA_BUCKET);
        assertThat(read.filler()).isEqualTo(Material.GRAY_STAINED_GLASS_PANE);
    }

    @Test
    @DisplayName("a file with fewer slots than buttons still draws, and says how many buttons it hides")
    void tooFewSlotsAreSaid() throws IOException {
        write("property-slots = [1, 2]\n");

        assertThat(layouts.read("contest", SHIPPED).layout().propertySlots())
                .describedAs("the operator's shape is still theirs; it is the silence that was wrong")
                .containsExactly(1, 2);
        assertThat(said).hasSize(1);
        assertThat(said.getFirst()).contains("contest.conf").contains("the last 1");
    }

    @Test
    @DisplayName("a file with a slot for every button says nothing")
    void enoughSlotsAreSilent() throws IOException {
        write("property-slots = [1, 2, 3]\n");

        layouts.read("contest", SHIPPED);

        assertThat(said).isEmpty();
    }

    @Test
    @DisplayName("a negative delete slot takes the delete button away, which is how an editor is made safe")
    void aNegativeDeleteSlotTakesItAway() throws IOException {
        write("delete-slot = -1\n");

        assertThat(layouts.read("contest", SHIPPED).layout().deleteSlot()).isEmpty();
    }

    @Test
    @DisplayName("a button outside the window costs the layout and not the plugin")
    void aButtonOutsideTheWindowIsRefused() throws IOException {
        write("""
              rows = 1
              back-slot = 40
              """);

        assertThat(layouts.read("contest", SHIPPED).layout()).isEqualTo(SHIPPED);
        assertThat(said).hasSize(1);
        assertThat(said.getFirst()).contains("contest.conf");
    }

    @Test
    @DisplayName("a block that is not a block keeps the shipped one and says so")
    void anUnknownMaterialIsSaid() throws IOException {
        write("back-icon = NOT_A_BLOCK\n");

        assertThat(layouts.read("contest", SHIPPED).layout().backIcon()).isEqualTo(Material.ARROW);
        assertThat(said).hasSize(1);
        assertThat(said.getFirst()).contains("NOT_A_BLOCK");
    }

    @Test
    @DisplayName("the number steps come off the file, so a big server does not click five hundred times")
    void theStepsComeOffTheFile() throws IOException {
        write("""
              numbers {
                capacity {
                  step = 5
                  shift = 100
                  min = 2
                  max = 400
                }
              }
              """);

        EditorLayouts.Steps shipped = new EditorLayouts.Steps(1L, 10L, 0L, 10L);
        EditorLayouts.Editor read = layouts.read("contest", SHIPPED);

        assertThat(read.stepsFor("capacity", shipped)).isEqualTo(new EditorLayouts.Steps(5L, 100L, 2L, 400L));
        assertThat(read.stepsFor("building-hours", shipped))
                .describedAs("a name the file says nothing about keeps what the editor ships with")
                .isEqualTo(shipped);
    }

    @Test
    @DisplayName("steps that move nothing cost that one button and are said")
    void impossibleStepsAreSaid() throws IOException {
        write("""
              numbers {
                capacity {
                  step = 0
                }
              }
              """);

        EditorLayouts.Steps shipped = new EditorLayouts.Steps(1L, 10L, 0L, 10L);

        assertThat(layouts.read("contest", SHIPPED).stepsFor("capacity", shipped))
                .isEqualTo(shipped);
        assertThat(said).hasSize(1);
        assertThat(said.getFirst()).contains("capacity");
    }

    private void write(String content) throws IOException {
        Path folder = dataFolder.resolve(EditorLayouts.FOLDER);
        Files.createDirectories(folder);
        Files.writeString(folder.resolve("contest.conf"), content, StandardCharsets.UTF_8);
    }
}
