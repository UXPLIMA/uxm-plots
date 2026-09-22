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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Both things an operator builds in game are built the same way.
 *
 * <p>Requirement eighty three names the two and then names the machinery: {@code EditorSpec} and
 * {@code EntityEditorView}, the same window grammar and the same delete gate as everywhere else. The
 * naming is the requirement. A second editor written its own way is a second grammar for an operator to
 * learn, a second place a delete can escape its confirmation, and a second pen that can lose a file.
 *
 * <p><b>The pen is the part that loses work silently.</b> A world file holds its patterns, its biome
 * choices, its layers and the operator's own comments about why the numbers are what they are. An editor
 * that built a fresh tree out of the eleven values it has buttons for, and saved that, would take all of
 * it away in one click, on a file that still parses, with no error anywhere. It surfaces months later
 * when somebody opens the file.
 *
 * <p>That rule was already written down for the contest pen and held by
 * {@code AnEditorWritesBackTheFileItReadTest}, which names that pen and only that pen. This asks it of
 * every pen there is, which is how a rule survives a second editor: the world editor was written after
 * the contest one, obeys the rule, and nothing would have noticed if it had not.
 *
 * <p>The delete gate the requirement names is asked about nowhere here, and twice deliberately. The gate
 * on a delete that exists is the view's own: its builder takes the confirm title or draws no button at
 * all, so a delete reached through it cannot be ungated and a case saying so could never fail. And the
 * decision under it, that the world editor has no delete because deleting the file would leave the world
 * on the disk and the claims pointing at it, is already held by
 * {@code AWorldEditorCannotUnmakeAWorldTest}. A second copy of a rule is the copy that drifts.
 */
final class AWorldAndAContestAreBuiltTheSameWayTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path GUI = MAIN.resolve(Path.of("adapter", "inbound", "gui"));

    private static final Path LAYOUTS = Path.of("src", "main", "resources", "editors");

    /** The two pens, which are the only classes that may write one of these files. */
    private static final List<Path> PENS = List.of(
            MAIN.resolve(Path.of("adapter", "outbound", "contest", "ContestSheet.java")),
            MAIN.resolve(Path.of("adapter", "outbound", "world", "WorldSheet.java")));

    /** Ways of making a tree that was never in a file. Any of them in a pen is a rebuilt file. */
    private static final List<String> FRESHTREE = List.of(
            "createNode(",
            "CommentedConfigurationNode.root(",
            "BasicConfigurationNode.root(",
            "ConfigurationNode.root(");

    /** Ways of putting bytes on a disk without the loader, which skips the read just as well. */
    private static final List<String> RAWWRITE =
            List.of("Files.writeString(", "Files.write(", "newBufferedWriter(", "FileWriter(");

    /**
     * What an editor of ours is built out of.
     *
     * <p>Requirement eighty three names two classes and our editors name one of them. That is right and
     * the first version of this case was wrong: {@code EntityEditorView} is what a module holds, and it
     * builds the {@code EditorSpec} itself out of what the module handed it. So the second half is asked
     * of the library rather than of us, below, which is the honest question: a plugin that named the spec
     * directly would be reaching past the view for no reason.
     */
    private static final List<String> GRAMMAR = List.of("EntityEditorView");

    private static final Pattern EDITORNAME = Pattern.compile("String EDITOR = \"([a-z-]+)\"");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** Every editor class we have, by the name its layout file goes under. */
    private static Map<String, Path> editors() throws IOException {
        Map<String, Path> found = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(GUI)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher named = EDITORNAME.matcher(codeOf(file));
                if (named.find()) {
                    found.put(named.group(1), file);
                }
            }
        }
        return found;
    }

    @Test
    @DisplayName("every layout we ship has an editor, and every editor has a layout")
    void thelayoutsAndTheEditorsAgree() throws IOException {
        List<String> shipped = new ArrayList<>();
        try (Stream<Path> files = Files.list(LAYOUTS)) {
            for (Path file : files.sorted().toList()) {
                String name = file.getFileName().toString();
                shipped.add(name.substring(0, name.lastIndexOf('.')));
            }
        }

        assertThat(shipped)
                .describedAs("a plugin with no editor layout is a plugin with no editor")
                .isNotEmpty();
        assertThat(editors().keySet())
                .describedAs("a layout with no editor draws nothing, and an editor with no layout falls"
                        + " back to a shape the operator cannot change. Requirement eighty three says"
                        + " both of these are built in game, which means both of them are files.")
                .containsExactlyInAnyOrderElementsOf(shipped);
    }

    @Test
    @DisplayName("the view the editors hold is still the one that builds a spec")
    void theviewIsStillTheSpec() {
        boolean carries = java.util.Arrays.stream(com.uxplima.uxmlib.menu.EntityEditorView.class.getDeclaredFields())
                .anyMatch(field -> field.getType() == com.uxplima.uxmlib.menu.EditorSpec.class);

        assertThat(carries)
                .describedAs("requirement eighty three names EditorSpec and EntityEditorView, and our"
                        + " editors hold the view because the view builds the spec. The day that stops"
                        + " being true the requirement's wording is stale and somebody has to decide"
                        + " which of the two it meant.")
                .isTrue();
    }

    @Test
    @DisplayName("every editor is the grammar the requirement names, not one of its own")
    void everyeditorIsTheSameGrammar() throws IOException {
        for (Map.Entry<String, Path> editor : editors().entrySet()) {
            String code = codeOf(editor.getValue());
            for (String named : GRAMMAR) {
                assertThat(code)
                        .describedAs(
                                "the %s editor does not use %s. A second grammar is a second thing"
                                        + " an operator learns and a second place every rule has to be kept.",
                                editor.getKey(), named)
                        .contains(named);
            }
        }
    }

    @Test
    @DisplayName("every pen reads the file before it writes it, so nothing outside the buttons is lost")
    void everypenReadsFirst() throws IOException {
        for (Path pen : PENS) {
            String code = codeOf(pen).replaceAll("\\s+", "");

            assertThat(code)
                    .describedAs(
                            "%s never loads. A pen that only saves writes whatever tree it was"
                                    + " handed, which is the eleven values with buttons and nothing else.",
                            pen.getFileName())
                    .contains(".load()");
            assertThat(code.indexOf(".load()"))
                    .describedAs("%s saves before it loads", pen.getFileName())
                    .isLessThan(code.indexOf(".save("));
            for (String fresh : FRESHTREE) {
                assertThat(code)
                        .describedAs(
                                "%s builds a tree with %s. Everything the operator wrote that has no"
                                        + " button, comments included, is gone the first time somebody clicks.",
                                pen.getFileName(), fresh)
                        .doesNotContain(fresh.replaceAll("\\s+", ""));
            }
            for (String raw : RAWWRITE) {
                assertThat(code)
                        .describedAs(
                                "%s writes bytes itself with %s, which skips the read the same way",
                                pen.getFileName(), raw)
                        .doesNotContain(raw.replaceAll("\\s+", ""));
            }
        }
    }
}
