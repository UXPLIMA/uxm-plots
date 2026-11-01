package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.uxplima.uxmlib.config.HoconConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A folder an earlier release wrote takes the names every plugin uses, and keeps what the operator wrote. */
class OneNameEachTest {

    @TempDir
    Path folder;

    @Test
    void theOldBoardAndTimeZoneKeysMoveToTheirNewNames() throws IOException {
        Path file = folder.resolve("config.conf");
        Files.writeString(file, """
                leaderboards {
                  size = 25
                }
                contests {
                  vote-reward {
                    timezone = "Europe/Istanbul"
                  }
                }
                """);

        assertThat(PluginSettings.bringUpToDate(file, getClass().getClassLoader()))
                .isTrue();

        HoconConfig config = HoconConfig.load(file);
        assertThat(config.nodeAt("leaderboards").virtual()).isTrue();
        assertThat(config.getInt("leaderboard.size", 0)).isEqualTo(25);
        assertThat(config.getString("contests.vote-reward.time-zone", "")).isEqualTo("Europe/Istanbul");
        assertThat(config.nodeAt("contests", "vote-reward", "timezone").virtual())
                .isTrue();
    }

    @Test
    void theOldEditorFolderMovesOnce() throws IOException {
        Files.createDirectories(folder.resolve("editors"));
        Files.writeString(folder.resolve("editors/contest.conf"), "rows = 4\n");

        assertThat(EditorLayouts.moveOldFolder(folder)).isTrue();
        assertThat(folder.resolve("editor/contest.conf")).hasContent("rows = 4");
        assertThat(folder.resolve("editors")).doesNotExist();
        assertThat(EditorLayouts.moveOldFolder(folder))
                .as("nothing left to move")
                .isFalse();
    }

    @Test
    void anEditorFolderAlreadyThereIsNotWrittenOver() throws IOException {
        Files.createDirectories(folder.resolve("editors"));
        Files.createDirectories(folder.resolve("editor"));

        assertThat(EditorLayouts.moveOldFolder(folder)).isFalse();
        assertThat(folder.resolve("editors")).exists();
    }
}
