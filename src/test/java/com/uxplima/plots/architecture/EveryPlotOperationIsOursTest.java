package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.uxplima.plots.domain.world.Surface;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The nine things this plugin does to a plot are its own, and none of them needs anything installed.
 *
 * <p>Requirement twenty two names them: reset to the world's layout, clear the build, set the floor
 * pattern, set the wall, set the border, set the biome, apply a starter template, apply a saved template,
 * and set the ground layer. That every one of them is reachable is held next door, by
 * {@code EveryOperationIsReachableTest}, which was written after two of them turned out to be reachable
 * by nobody.
 *
 * <p>What is held here is the first half of the sentence: <b>they are ours.</b> Every competitor in this
 * market hands its block work to WorldEdit and tells the operator to install it, and a plot plugin that
 * does that has a first install that does nothing until a second download. Requirement twenty nine says
 * this one never requires an editor, so the work has to be ours, and the way that breaks is not a
 * decision anybody announces: it is one convenient call, added to one operation, on an afternoon when an
 * editor happened to be on the test server.
 *
 * <p>So nothing on the path that writes blocks may reach a third party at all. Not the queue, not the
 * plans, not the templates. The editor has exactly one job in this plugin and it is the opposite one:
 * holding somebody else's edit inside the plot, which is requirement thirty, and that seam writes no
 * block of its own.
 *
 * <p>The nine are a list and a list is written down rather than read off the tree, because the tree is
 * what it is being checked against. What keeps it honest is that each entry names the thing that proves
 * it, so an entry nobody can point at is a red build rather than a line in a table.
 */
final class EveryPlotOperationIsOursTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path OPERATIONS = MAIN.resolve(Path.of("adapter", "outbound", "work", "PlotOperations.java"));

    private static final Path TEMPLATES = MAIN.resolve(Path.of("adapter", "inbound", "PlotTemplates.java"));

    private static final Path BOUNDARY = MAIN.resolve(Path.of("adapter", "inbound", "EditBoundaries.java"));

    /** Everything that walks a plot writing blocks, and the plans it walks with. */
    private static final List<Path> THE_PATH = List.of(
            MAIN.resolve(Path.of("adapter", "outbound", "work")), MAIN.resolve(Path.of("domain", "work")), TEMPLATES);

    /** What a third party looks like when it arrives: a library seam, or the editor's own package. */
    private static final List<String> SOMEBODY_ELSE =
            List.of("com.uxplima.uxmlib.hook", "com.sk89q", "EditGuard", "EditBoundary");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** Requirement twenty two's nine, each beside the thing in the tree that is it. */
    private static Map<String, String> theNine() {
        Map<String, String> named = new LinkedHashMap<>();
        named.put("reset to the world's layout", "OPERATIONS:public Optional<Integer> reset(");
        named.put("clear the build", "OPERATIONS:public Optional<Integer> clear(");
        named.put("set the floor pattern", "SURFACE:FLOOR");
        named.put("set the wall", "SURFACE:WALL");
        named.put("set the border", "SURFACE:BORDER");
        named.put("set the ground layer", "SURFACE:GROUND");
        named.put("set the biome", "OPERATIONS:public Optional<Integer> setBiome(");
        named.put("apply a starter template", "TEMPLATES:public void startOff(");
        named.put("apply a saved template", "TEMPLATES:public void apply(");
        return Map.copyOf(named);
    }

    @Test
    @DisplayName("all nine of them are here, and each one can be pointed at")
    void allnineAreHere() throws IOException {
        String operations = codeOf(OPERATIONS);
        String templates = codeOf(TEMPLATES);
        List<String> faces = new ArrayList<>();
        for (Surface face : Surface.values()) {
            faces.add(face.name());
        }
        List<String> missing = new ArrayList<>();

        for (Map.Entry<String, String> one : theNine().entrySet()) {
            String[] where = one.getValue().split(":", 2);
            boolean found =
                    switch (where[0]) {
                        case "OPERATIONS" -> operations.contains(where[1]);
                        case "TEMPLATES" -> templates.contains(where[1]);
                        default -> faces.contains(where[1]);
                    };
            if (!found) {
                missing.add(one.getKey());
            }
        }

        assertThat(missing)
                .describedAs("requirement twenty two is a list of nine, and a list is the easiest kind of"
                        + " requirement to half build: eight of nine looks exactly like nine until"
                        + " somebody asks for the one nobody wrote")
                .isEmpty();
    }

    @Test
    @DisplayName("a plot has four faces and no fewer, because three of the nine are the other three")
    void aplotHasFourFaces() {
        assertThat(Surface.values())
                .describedAs("the floor, the wall, the border and the ground are four of the nine, and"
                        + " they are one method told apart by this")
                .hasSize(4);
    }

    @Test
    @DisplayName("nothing that writes a block on a plot reaches another plugin")
    void nothingOnThePathReachesAnybodyElse() throws IOException {
        List<String> borrowed = new ArrayList<>();

        for (Path file : everyFileOnThePath()) {
            String code = codeOf(file);
            for (String other : SOMEBODY_ELSE) {
                if (code.contains(other)) {
                    borrowed.add(file.getFileName() + " names " + other);
                }
            }
        }

        // Every competitor hands this work to an editor. One convenient call, added to one operation on
        // an afternoon when an editor happened to be on the test server, is the whole of how a plugin
        // stops working on a bare install, and nothing about it looks like a decision at the time.
        assertThat(borrowed)
                .describedAs("these nine are ours and they work with nothing else installed, which is only"
                        + " true while nothing on the path that writes blocks knows anybody else exists")
                .isEmpty();
    }

    @Test
    @DisplayName("the editor seam holds an edit and writes no block of its own")
    void theeditorSeamOnlyHolds() throws IOException {
        String boundary = codeOf(BOUNDARY);

        // The one place an editor is allowed to appear, and it is the opposite job: requirement thirty is
        // about holding somebody else's edit inside the plot. A seam that also did work would be the nine
        // going through an editor by the back door.
        assertThat(boundary)
                .describedAs("holding an edit is not doing one, and a boundary that reached the work queue"
                        + " would be an editor writing our blocks")
                .doesNotContain("PlotOperations")
                .doesNotContain("PlotWorkQueue");
    }

    /** Every file on the block writing path, folders walked and single files taken as they are. */
    private static List<Path> everyFileOnThePath() throws IOException {
        List<Path> found = new ArrayList<>();
        for (Path where : THE_PATH) {
            if (Files.isDirectory(where)) {
                try (Stream<Path> walking = Files.walk(where)) {
                    found.addAll(walking.filter(path -> path.toString().endsWith(".java"))
                            .toList());
                }
            } else {
                found.add(where);
            }
        }
        assertThat(found)
                .describedAs("a walk that finds no files would pass the test below by having nothing to"
                        + " look at, which is how a guard dies quietly")
                .hasSizeGreaterThan(10);
        return found;
    }
}
