package com.uxplima.plots.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A shipped example is written once: a file on disk is noted, a missing one is written once and never again. */
final class WrittenOnceTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("a missing example is written the first time and not after it was deleted")
    void writtenOnce() {
        WrittenOnce first = new WrittenOnce(folder);
        assertThat(first.shouldWrite("contests/example.conf")).isTrue();
        first.save();

        assertThat(new WrittenOnce(folder).shouldWrite("contests/example.conf"))
                .describedAs("still missing, so the operator deleted it")
                .isFalse();
    }

    @Test
    @DisplayName("a server that had the file before the list existed has it noted, and one it lacked is written once")
    void anOlderServerIsNoted() throws IOException {
        Files.createDirectories(folder.resolve("worlds"));
        Files.writeString(folder.resolve("worlds").resolve("creative.conf"), "plot-size = 64");
        WrittenOnce upgrading = new WrittenOnce(folder);

        assertThat(upgrading.shouldWrite("worlds/creative.conf")).isFalse();
        assertThat(upgrading.shouldWrite("catalogues/new.conf"))
                .describedAs("a file a later release adds reaches a server that has run for a year")
                .isTrue();
        upgrading.save();
        Files.delete(folder.resolve("worlds").resolve("creative.conf"));

        assertThat(new WrittenOnce(folder).shouldWrite("worlds/creative.conf")).isFalse();
    }
}
