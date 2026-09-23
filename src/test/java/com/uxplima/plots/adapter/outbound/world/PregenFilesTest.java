package com.uxplima.plots.adapter.outbound.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * How far a world has generated ahead, kept in the world's own folder, and never guessed at.
 *
 * <p>A mark read wrong leaves a band of the world ungenerated with nothing saying so, so a mark that cannot be read
 * is no mark and the walk starts again. A name that climbs out of the world container is refused before any file
 * is touched, because the name comes from an operator's file and the mark is written next to the world's own
 * data.
 */
final class PregenFilesTest {

    @TempDir
    Path container;

    private final List<String> said = new ArrayList<>();
    private PregenFiles marks;

    @BeforeEach
    void setUp() throws IOException {
        Files.createDirectories(container.resolve("creative"));
        marks = new PregenFiles(container::resolve, said::add);
    }

    @Test
    @DisplayName("a mark written is the mark read, in the world's own folder")
    void aMarkRoundTrips() {
        marks.remember("creative", 1234L);

        assertThat(marks.doneIn("creative")).isEqualTo(1234L);
        assertThat(container.resolve("creative").resolve(PregenFiles.FILE)).isRegularFile();
        assertThat(said).isEmpty();
    }

    @Test
    @DisplayName("a world with no mark has walked nothing")
    void noMarkIsNought() {
        assertThat(marks.doneIn("creative")).isZero();
    }

    @Test
    @DisplayName("a mark that cannot be read starts the walk again, and says so")
    void anUnreadableMarkStartsAgain() throws IOException {
        Files.writeString(container.resolve("creative").resolve(PregenFiles.FILE), "done = {{{ not hocon");

        assertThat(marks.doneIn("creative")).isZero();
        assertThat(said).singleElement().asString().contains("creative").contains("from the start");
    }

    @Test
    @DisplayName("a negative mark written by hand reads as nothing walked")
    void aNegativeMarkIsNought() throws IOException {
        Files.writeString(container.resolve("creative").resolve(PregenFiles.FILE), "done = -50");

        assertThat(marks.doneIn("creative")).isZero();
    }

    @Test
    @DisplayName("a name that climbs out of the world container is refused, and nothing is written outside it")
    void aNameCannotClimbOut() {
        marks.remember("../escaped", 7L);
        marks.remember("nested/world", 7L);

        assertThat(container.resolve("..").resolve("escaped").normalize()).doesNotExist();
        assertThat(marks.doneIn("../escaped")).isZero();
        assertThat(said).hasSize(3).allMatch(line -> line.contains("is not the name of a world"));
    }

    @Test
    @DisplayName("a world that has no folder yet is not marked, because nothing of it has been generated")
    void noFolderNoMark() {
        marks.remember("nether", 9L);

        assertThat(container.resolve("nether")).doesNotExist();
    }
}
