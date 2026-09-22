package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The in game editor reads the file before it writes it, and writes back the tree it read.
 *
 * <p>The file is the contest. That is the sentence {@code ContestSpec} opens with and it is what makes an
 * operator able to read one file and know what will happen. An editor is the thing that would quietly make
 * it a lie.
 *
 * <p>A contest file holds far more than the eleven settings the editor has buttons for. The reward ladder
 * is what the contest pays out. The jury is who decides it. The pool of fresh plots is the ground it hands
 * out. Above them sit the operator's own comments saying why the hours are what they are. An editor that
 * built a fresh tree from the settings it knows, and saved that, would take every one of those away in one
 * click, with no error, on a file that still parses.
 *
 * <p>And it would not be found. The editor would look right, the eleven values would be correct, and the
 * loss would surface on the day the contest closed and paid nobody. That is why this is a fence and not a
 * code review note: the defect is invisible at the moment it is written and expensive at the moment it is
 * read.
 *
 * <p>So the rule has two halves and both are here. The sheet loads before it saves and builds no tree of
 * its own, and the editor writes no file itself: it has one pen and the pen is the sheet. An editor that
 * reached for a loader of its own would be a second copy of this rule, and the copy that drifts is the one
 * nobody reads.
 */
final class AnEditorWritesBackTheFileItReadTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The one pen: the only class that may write a contest file. */
    private static final Path SHEET = MAIN.resolve(Path.of("adapter", "outbound", "contest", "ContestSheet.java"));

    /** The window that drives it. */
    private static final Path EDITOR = MAIN.resolve(Path.of("adapter", "inbound", "gui", "ContestEditor.java"));

    /** Ways of making a tree that was never in a file. Any of these in the pen is a rebuilt contest. */
    private static final List<String> FRESH_TREE = List.of(
            "createNode(",
            "CommentedConfigurationNode.root(",
            "BasicConfigurationNode.root(",
            "ConfigurationNode.root(");

    /** Ways of putting bytes on a disk without the loader, which would skip the read just as well. */
    private static final List<String> RAW_WRITE =
            List.of("Files.writeString(", "Files.write(", "newBufferedWriter(", "FileWriter(");

    /**
     * Source with its comments gone and its whitespace collapsed.
     *
     * <p>Whitespace-free because the formatter wraps a long call chain wherever it likes, so a literal
     * written the way a human types it matches nothing. This repository has shipped that defect once
     * already: see {@code docs/notes/2026-09-22-a-formatter-can-pass-a-guard.md}.
     */
    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "")
                .replaceAll("\\s+", "");
    }

    /**
     * One method's body, cut out by counting braces from its signature.
     *
     * <p>A whole file is the wrong thing to search. The reader beside this one loads a file too, and an
     * ordering read across two methods answers a question nobody asked: that defect has been shipped here
     * as well.
     */
    private static String bodyOf(String code, String signature) {
        int at = code.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "the guard is looking for '%s' and this file no longer has it, so it is"
                                + " guarding nothing. Point it at the method this was renamed to",
                        signature)
                .isNotNegative();
        int open = code.indexOf('{', at + signature.length());
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    @Test
    @DisplayName("the pen loads the file before it saves it")
    void itLoadsBeforeItSaves() throws IOException {
        String body = bodyOf(codeOf(SHEET), "publicbooleanwrite(");

        int loaded = body.indexOf("loader.load()");
        int saved = body.indexOf("loader.save(");

        assertThat(loaded)
                .describedAs("a write that never read is a write of whatever this release happens to know,"
                        + " and the reward ladder is not one of those things")
                .isNotNegative();
        assertThat(saved).isNotNegative();
        assertThat(loaded)
                .describedAs("the load has to come first. A save of a tree built after it is the same"
                        + " rebuilt file with one extra call in front of it")
                .isLessThan(saved);
    }

    @Test
    @DisplayName("the pen builds no tree of its own, and puts no bytes down without the loader")
    void itBuildsNoTreeOfItsOwn() throws IOException {
        String body = bodyOf(codeOf(SHEET), "publicbooleanwrite(");
        List<String> found = new ArrayList<>();

        for (String verb : FRESH_TREE) {
            if (body.contains(verb.replace(" ", ""))) {
                found.add(verb);
            }
        }
        for (String verb : RAW_WRITE) {
            if (body.contains(verb.replace(" ", ""))) {
                found.add(verb);
            }
        }

        assertThat(found)
                .describedAs("every one of these writes a file that was not read first, so every one of"
                        + " them loses the reward ladder, the jury, the fresh plot pool and the operator's"
                        + " own comments in a single click")
                .isEmpty();
    }

    @Test
    @DisplayName("the window has no pen of its own")
    void theWindowWritesNothingItself() throws IOException {
        String code = codeOf(EDITOR);
        List<String> found = new ArrayList<>();

        if (code.contains("HoconConfigurationLoader")) {
            found.add("HoconConfigurationLoader");
        }
        for (String verb : RAW_WRITE) {
            if (code.contains(verb.replace(" ", ""))) {
                found.add(verb);
            }
        }

        assertThat(found)
                .describedAs("a window that wrote a file itself would be a second copy of the read before"
                        + " write rule, and the copy that drifts is the one nobody reads")
                .isEmpty();
        assertThat(code)
                .describedAs("it goes through the one pen instead")
                .contains("sheet.write(")
                .contains("sheet.delete(");
    }

    @Test
    @DisplayName("the pen really writes, so a clean pass is not an editor that changes nothing")
    void thePenReallyWrites() throws IOException {
        String body = bodyOf(codeOf(SHEET), "publicbooleanwrite(");

        assertThat(body)
                .describedAs("if the save went, the three tests above would all pass by nothing ever"
                        + " reaching a disk, which is how a guard dies quietly")
                .contains("loader.save(")
                .contains("root.node(path.toArray()).set(");
    }
}
