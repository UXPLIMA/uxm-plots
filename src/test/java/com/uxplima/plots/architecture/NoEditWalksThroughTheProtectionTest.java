package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A world editor's edit is held inside the plot somebody may build on, and nothing here touches WorldEdit
 * to do it.
 *
 * <p>This is the one hole every other protection in this plugin cannot see. A place, a break, a bucket and
 * a piston all arrive as Bukkit events and a listener refuses them. A {@code //set} arrives as none of
 * those: it goes through WorldEdit's own pipeline, writes blocks straight into the world, and every
 * listener in this plugin sees nothing at all. A plugin whose protection is listeners alone is a plugin
 * that one command walks through, and the first player to notice owns every build on the server.
 *
 * <p>So there are two rules and they pull in opposite directions, which is why they are guarded together.
 * The boundary has to exist, and it has to be reached without this plugin ever naming a class that may not
 * be on the server: a class that names an absent plugin's type throws {@code NoClassDefFoundError} the
 * moment it links, and it would take the whole plugin down on every server without an editor, which is most
 * of them.
 */
final class NoEditWalksThroughTheProtectionTest {

    private static final Path SOURCE = Path.of("src", "main", "java");

    private static final Path MAIN = SOURCE.resolve(Path.of("com", "uxplima", "plots"));

    /** The rule. */
    private static final Path BOUNDARY = MAIN.resolve(Path.of("adapter", "inbound", "EditBoundaries.java"));

    /** Where it is installed. */
    private static final Path MODULE = MAIN.resolve(Path.of("bootstrap", "PluginModule.java"));

    /** Every line of this file that imports a world editor's own type. */
    private static List<String> editorImportsIn(Path file) throws IOException {
        List<String> named = new ArrayList<>();
        int number = 0;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            number++;
            if (line.startsWith("import ") && line.contains("com.sk89q")) {
                named.add(file.getFileName() + ":" + number + " " + line.strip());
            }
        }
        return named;
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("nothing here names a world editor's own types")
    void noEditorTypeIsNamedHere(@org.junit.jupiter.api.io.TempDir Path folder) throws IOException {
        // The reader first. This test passes when it finds nothing, and it would find nothing the day the
        // scan was pointed at the wrong tree or the wrong word. A plugin that names no editor type and a
        // reader that cannot see one read the same, which is how a guard dies quietly.
        Path fixture = Files.writeString(
                folder.resolve("Named.java"), "import com.sk89q.worldedit.WorldEdit;\n", StandardCharsets.UTF_8);

        assertThat(editorImportsIn(fixture))
                .describedAs("a reader that cannot see an editor import guards nothing at all")
                .isNotEmpty();

        List<String> named = new ArrayList<>();

        try (Stream<Path> files = Files.walk(SOURCE)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                named.addAll(editorImportsIn(file));
            }
        }

        assertThat(named)
                .describedAs("a class that names an absent plugin's type throws NoClassDefFoundError when"
                        + " it links, and that would take this plugin down on every server without an"
                        + " editor, which is most of them. The library holds the type and the presence"
                        + " check together and answers that there is nothing to guard")
                .isEmpty();
    }

    @Test
    @DisplayName("the boundary is installed, so the hole is actually closed")
    void theboundaryIsInstalled() throws IOException {
        String module = codeOf(MODULE).replaceAll("\\s+", "");

        assertThat(module)
                .describedAs("without this the guard above passes on a plugin that names no editor type"
                        + " because it does nothing about editors at all, which is the state this plugin"
                        + " was in until the boundary was written")
                .contains("EditGuard.forServer()")
                .contains(".install(newEditBoundaries(")
                .contains("editGuard.uninstall()");
    }

    @Test
    @DisplayName("the boundary refuses the road and the unclaimed, rather than merely asking about them")
    void theboundaryRefusesWhatItAsksAbout() throws IOException {
        // The body of one method, and the answers and not the questions. A guard that checks a call is
        // present is checking that somebody typed a word: this repository has shipped that mistake twice
        // and it got through here once more while this test was being written. A version that works out
        // which plot a block is in and then lets every block through would satisfy every "contains".
        // See docs/notes/2026-09-22-a-formatter-can-pass-a-guard.md.
        String body = bodyOf(codeOf(BOUNDARY), "publicbooleanmayChange(");

        // The lookup every listener uses, which answers road for a road and the build for the road a merge
        // opened.
        int road = body.indexOf("where.plotAt(");
        int unclaimed = body.indexOf("plots.find(");
        int trusted = body.indexOf("TrustGrade.BUILD");

        assertThat(road).isNotNegative();
        assertThat(unclaimed).isGreaterThan(road);
        assertThat(trusted).isGreaterThan(unclaimed);

        // The first answer after the lookup, and not any answer before the plot is read. The freeze refuses in
        // that stretch as well, and a break that let the road through passed while the freeze's refusal stood
        // in for it.
        assertThat(body.substring(body.indexOf("return", road)))
                .describedAs("a road is nobody's to build on by hand, and an edit that crossed one is an"
                        + " edit that joined two plots together")
                .startsWith("returnfalse;");
        assertThat(body.substring(unclaimed, trusted))
                .describedAs("an edit over ground nobody has claimed is the cheapest way there is to take"
                        + " a hundred plots, and it is the refusal that sounds most reasonable to remove")
                .contains("returnfalse;");
        assertThat(body)
                .describedAs("and staff are excused, off the edit rather than off the server")
                .contains("edit.holds(PlotAccess.BYPASS)")
                .contains("returntrue;");
    }

    /**
     * One method's body, cut out by counting braces.
     *
     * <p>An ordering assertion reads one method body, always, and never a file. Two calls in two different
     * methods are in whatever order somebody declared the methods in, which is not an order anything runs
     * in.
     */
    private static String bodyOf(String code, String signature) {
        String tight = code.replaceAll("\\s+", "");
        int at = tight.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "the guard is looking for '%s' and it is not there any more, so it guards"
                                + " nothing. Point it at the method this was renamed to",
                        signature)
                .isNotNegative();
        int open = tight.indexOf('{', at + signature.length());
        int depth = 0;
        for (int index = open; index < tight.length(); index++) {
            char character = tight.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return tight.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    @Test
    @DisplayName("a refused block is answered rather than thrown over")
    void nothingThrowsAtTheEditor() throws IOException {
        String code = codeOf(BOUNDARY);
        List<String> found = new ArrayList<>();

        for (String throwing : List.of("throw new", "throws ")) {
            if (code.contains(throwing)) {
                found.add(throwing);
            }
        }

        assertThat(found)
                .describedAs("a throw aborts the whole edit at whatever block it reached, leaving half of"
                        + " it applied with nothing saying which half. Answering no leaves everything"
                        + " inside the plot written and everything outside it untouched, which is the"
                        + " only outcome a player can reason about")
                .isEmpty();
    }
}
