package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import com.uxplima.uxmlib.text.language.Languages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A line a release adds has to reach a server whose language files were written by an older release.
 *
 * <p>Those files are the operator's and are never rewritten, so a key they lack has to be read from the same
 * language's file inside the jar. The catalogue was read from the folder alone, so such a key fell through to the
 * English its code carries: a Turkish lobby read the reset time of a board as "8d 5h", and every cosmetic by its
 * English name. Found on 2026-10-23 and closed in every plugin the same day.
 */
final class NewWordsReachAnOldServerTest {

    @Test
    @DisplayName("a key the operator's Turkish file lacks is read from the jar's Turkish file")
    void aMissingKeyIsReadFromTheJar(@TempDir Path folder) throws IOException {
        Files.writeString(
                folder.resolve("messages_tr.conf"),
                "admin {\n  world-list {\n    header = \"<h:'Parsel dünyaları'>\"\n  }\n}\n",
                StandardCharsets.UTF_8);

        Languages read = Languages.load(folder, Locale.ENGLISH, getClass().getClassLoader(), "messages");

        assertThat(read.entries().get(Locale.forLanguageTag("tr")))
                .containsEntry("admin.world-list.header", "<h:'Parsel dünyaları'>")
                .containsEntry("board-name.honours", "Yarışma ödülleri");
    }

    @Test
    @DisplayName("the plugin loads its catalogue over the files its jar ships")
    void theBootReadsTheJarUnderneath() throws IOException {
        String boot = Files.readString(
                Path.of("src", "main", "java", "com", "uxplima", "plots", "bootstrap", "PluginModule.java"),
                StandardCharsets.UTF_8);

        assertThat(boot.replaceAll("\\s+", ""))
                .describedAs("Languages.load without the class loader reads the folder alone, and every key a release"
                        + " adds then reads in English on a server that already had its language files")
                .contains("getClass().getClassLoader(),MESSAGES)");
    }
}
