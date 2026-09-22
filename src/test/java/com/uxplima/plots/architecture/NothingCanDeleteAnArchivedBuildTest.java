package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * There is no way to take a build out of the archive.
 *
 * <p>Not a method behind a permission, not a method nobody calls, not a cap that drops the oldest: no
 * method. An archive with a delete is a history, and a history is something an argument can be won by
 * editing. The whole value of the thing is that last year's winner is last year's winner.
 *
 * <p>Three ways in exist to close and this closes all three. The file can be deleted, so the class that
 * writes it has no verb that deletes. The row can be deleted or rewritten, so the store has no statement
 * that does. And the folder can be caught by somebody else's delete, so it is rooted somewhere the line
 * that deletes a plot's history cannot reach.
 *
 * <p>The third is the one that would actually happen. A plot's history is deleted by deleting the plot's
 * folder, on an abandon, a staff delete and a take-back, and an archive one level down would go with it in
 * a line nobody would think to read.
 *
 * <p>Requirement sixty three: the winning build outlives the plot, so no reset, sale or abandon reaches it.
 */
final class NothingCanDeleteAnArchivedBuildTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path FILES = MAIN.resolve(Path.of("adapter", "outbound", "snapshot", "ArchiveFiles.java"));

    private static final Path PORT = MAIN.resolve(Path.of("application", "port", "ArchiveRepository.java"));

    private static final Path STORE =
            MAIN.resolve(Path.of("adapter", "outbound", "store", "SqlArchiveRepository.java"));

    private static final Path ROOT = MAIN.resolve(Path.of("bootstrap", "PluginModule.java"));

    /** The body of a file with the javadoc stripped, so a word in a comment cannot fail a test. */
    private static String codeOf(Path file) throws IOException {
        String source = Files.readString(file, StandardCharsets.UTF_8);
        return source.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("the writer has no verb that deletes a file")
    void thewriterCannotDelete() throws IOException {
        String code = codeOf(FILES);

        assertThat(code)
                .describedAs("keep and read are the whole of what this class does. A third verb is the one"
                        + " that empties the archive, whatever it is called.")
                .doesNotContain("forget")
                .doesNotContain("Files.delete")
                .doesNotContain("deleteIfExists");
    }

    @Test
    @DisplayName("the port has no way to take a row out")
    void theportCannotDelete() throws IOException {
        String code = codeOf(PORT);

        assertThat(code)
                .describedAs("a port method is a promise. A promise to delete an archived build is one"
                        + " somebody will eventually keep.")
                .doesNotContain("void remove")
                .doesNotContain("void forget")
                .doesNotContain("void delete");
    }

    @Test
    @DisplayName("the store writes rows and never unwrites them")
    void thestoreOnlyInserts() throws IOException {
        String code = codeOf(STORE);

        assertThat(code)
                .describedAs("an update rewrites last year's winner when this year's contest file is"
                        + " edited, and a delete loses them outright")
                .doesNotContain("DELETE")
                .doesNotContain("UPDATE ");
    }

    @Test
    @DisplayName("the archive is rooted where a plot's history is not")
    void thearchiveIsItsOwnRoot() throws IOException {
        String code = codeOf(ROOT);
        // Read without whitespace, because the formatter is free to break a call chain across lines and a
        // guard that matched the formatted text would pass the nesting it exists to catch. It did, once.
        String packed = code.replaceAll("\\s+", "");

        assertThat(packed)
                .describedAs("a plot's history is deleted by deleting the plot's folder. An archive under"
                        + " that root goes with it, in a line nobody would think to read.")
                .contains("resolve(ARCHIVE)")
                .doesNotContain("resolve(SNAPSHOTS).resolve(ARCHIVE)");
        assertThat(archiveFolderName(code))
                .describedAs("the two folders have to be different names as well as different calls")
                .isNotEqualTo(snapshotFolderName(code));
    }

    private static String archiveFolderName(String code) {
        return between(code, "String ARCHIVE = \"");
    }

    private static String snapshotFolderName(String code) {
        return between(code, "String SNAPSHOTS = \"");
    }

    private static String between(String code, String after) {
        int start = code.indexOf(after);
        assertThat(start)
                .describedAs("the folder constant %s has been renamed, and this guard now proves nothing", after)
                .isNotNegative();
        int from = start + after.length();
        return code.substring(from, code.indexOf('"', from));
    }
}
