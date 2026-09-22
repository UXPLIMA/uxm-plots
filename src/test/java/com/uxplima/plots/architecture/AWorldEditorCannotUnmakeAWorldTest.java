package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The window that sets a world up cannot change what is already in its ground, and cannot take it away.
 *
 * <p>Two rules, one idea: a world outlives its file. The grid, the layers, the walls, the road material
 * and the biome went into chunks when the world was generated, and the claims went into a database that
 * names them. Neither is the file's to change and neither is a button's to undo.
 *
 * <p><b>A shape button would be a button that lies.</b> {@code WorldShapes} refuses a shape that disagrees
 * with the ground whoever wrote it, so a plot size button would let an operator click a number, watch it
 * refuse in the console, and click it again. Offering a control that cannot work is worse than offering
 * none: the operator learns the plugin is broken rather than that the world is settled.
 *
 * <p><b>A delete button would be a button that cannot be undone.</b> Deleting a world's file does not
 * delete the world. It makes the plugin forget a world that is still on the disk with everybody's builds
 * in it, while every claim in the database goes on naming it, and there is no obvious way back. A world
 * goes away by the operator deleting the world, with the server stopped and their hands on the files.
 *
 * <p>Neither rule is a list somebody keeps up to date. The paths the shape owns are read out of
 * {@code ShapeCodec}, which is the one class that reads them, so a part added to the settled shape becomes
 * forbidden on this window the same afternoon and with nothing to remember.
 *
 * <p>Requirement three: a size change needs a new world, and the plugin says so rather than trying.
 */
final class AWorldEditorCannotUnmakeAWorldTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The one class that reads the settled shape, and therefore the list of what the shape owns. */
    private static final Path CODEC = MAIN.resolve(Path.of("adapter", "outbound", "world", "ShapeCodec.java"));

    /** The window. */
    private static final Path EDITOR = MAIN.resolve(Path.of("adapter", "inbound", "gui", "WorldEditor.java"));

    /** Its pen. */
    private static final Path SHEET = MAIN.resolve(Path.of("adapter", "outbound", "world", "WorldSheet.java"));

    /** A configuration path in a node call: {@code node("plot-size")}, {@code node("walls", "body")}. */
    private static final Pattern NODE_PATH = Pattern.compile("\"([a-z][a-z0-9-]*)\"");

    /** Ways of putting bytes on a disk without the pen. */
    private static final List<String> RAW_WRITE =
            List.of("Files.writeString(", "Files.write(", "newBufferedWriter(", "FileWriter(", "Files.delete");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /**
     * Every configuration path the settled shape is read and written under.
     *
     * <p>Read off the codec rather than listed here. A list would be the very thing this guard exists to
     * stop anybody relying on: it would be right on the day it was written and silently short the day
     * somebody gave the shape another part.
     */
    private static Set<String> pathsOfTheShape() throws IOException {
        String code = codeOf(CODEC);
        Set<String> paths = new LinkedHashSet<>();
        Matcher quoted = NODE_PATH.matcher(code);
        while (quoted.find()) {
            paths.add(quoted.group(1));
        }
        return paths;
    }

    @Test
    @DisplayName("the shape's own paths are read off the class that reads them, not off a list here")
    void thereaderFindsThem() throws IOException {
        Set<String> paths = pathsOfTheShape();

        assertThat(paths)
                .describedAs("a reader that found nothing would let the test below pass by having nothing"
                        + " to look for, which is how a guard dies quietly")
                .contains("plot-size", "road-size", "layers", "walls", "biome", "road-material");
    }

    @Test
    @DisplayName("the window offers no button for anything that is already in the ground")
    void itoffersNoShapeButton() throws IOException {
        String code = codeOf(EDITOR);
        List<String> offered = new ArrayList<>();

        for (String path : pathsOfTheShape()) {
            if (code.contains('"' + path + '"')) {
                offered.add(path);
            }
        }

        assertThat(offered)
                .describedAs("the shape is refused whoever writes it, so a button for one lets an operator"
                        + " click a number, watch it refuse in the console, and click it again. Offering a"
                        + " control that cannot work teaches them the plugin is broken rather than that"
                        + " the world is settled. A different plot size needs a new world")
                .isEmpty();
    }

    @Test
    @DisplayName("nothing here can take a world away")
    void nothingDeletesAWorld() throws IOException {
        String editor = codeOf(EDITOR);
        String sheet = codeOf(SHEET);
        List<String> found = new ArrayList<>();

        if (editor.contains(".onDelete(")) {
            found.add("the window has a delete button");
        }
        if (sheet.contains("deleteIfExists") || sheet.contains("Files.delete")) {
            found.add("the pen can delete a file");
        }
        for (String verb : RAW_WRITE) {
            if (editor.contains(verb)) {
                found.add("the window writes files itself: " + verb);
            }
        }

        assertThat(found)
                .describedAs("deleting a world's file does not delete the world. It makes the plugin forget"
                        + " a world still on the disk with everybody's builds in it, while every claim in"
                        + " the database goes on naming it, and there is no obvious way back")
                .isEmpty();
    }

    @Test
    @DisplayName("the window really edits, so a clean pass is not a window with nothing on it")
    void itreallyEdits() throws IOException {
        String code = codeOf(EDITOR);

        assertThat(code)
                .describedAs("if this went, the tests above would pass by the window offering nothing at"
                        + " all, which is the shape a guard fails to see")
                .contains("sheet.write(")
                .contains("worlds.reload(");
        assertThat(code.split("buttons\\.add\\(", -1).length - 1)
                .describedAs("a world has more than a couple of settings that are not in its ground, and a"
                        + " window that lost most of them would still pass every rule above")
                .isGreaterThanOrEqualTo(8);
    }
}
