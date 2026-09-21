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
 * A board is built on a timer and read from a snapshot, and nothing reads one by building it.
 *
 * <p>The boards are the one cache in this plugin. Everything else refuses to store what it can work out,
 * because a stored copy goes stale and nothing knows to fix it; a board is different, because it is a
 * running order over every plot on the server and a scoreboard asks for it several times a second per
 * player. Being a minute out of date is not a defect. Sorting fifty thousand plots on a placeholder tick
 * is, and it is the shape of defect that only appears on the server that is big enough to mind.
 *
 * <p>So the only caller of the builder is the composition root, where the timer is. Anything else that
 * called it would be a placeholder, a command or a menu sorting the whole server: it would work perfectly
 * on the test server and take down the one with fifty thousand plots.
 *
 * <p>And the snapshot has to be replaced whole rather than edited, or a reader would see half a board.
 */
final class NoBoardIsBuiltOnAPlaceholderTickTest {

    private static final Path SOURCE_ROOT = Path.of("src", "main", "java");

    private static final Path BOARDS =
            SOURCE_ROOT.resolve(Path.of("com", "uxplima", "plots", "application", "Leaderboards.java"));

    private static final Path ROOT =
            SOURCE_ROOT.resolve(Path.of("com", "uxplima", "plots", "bootstrap", "PluginModule.java"));

    @Test
    @DisplayName("only the composition root builds a board, because only it holds the timer")
    void onlytherootBuildsABoard() throws IOException {
        List<String> builders = new ArrayList<>();

        try (Stream<Path> files = Files.walk(SOURCE_ROOT)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(BOARDS) || file.equals(ROOT)) {
                    continue;
                }
                if (Files.readString(file, StandardCharsets.UTF_8).contains(".rebuild()")) {
                    builders.add(file.getFileName().toString());
                }
            }
        }

        assertThat(builders)
                .describedAs("Building a board sorts every plot on the server. A placeholder, a command or a"
                        + " menu that did it would work perfectly on a test server and take down the one"
                        + " with fifty thousand plots. Read the snapshot the timer built.")
                .isEmpty();
    }

    @Test
    @DisplayName("the snapshot is replaced whole, so a reader never sees half a board")
    void thesnapshotIsReplacedWhole() throws IOException {
        String source = Files.readString(BOARDS, StandardCharsets.UTF_8);

        assertThat(source)
                .describedAs("the snapshot is read from whichever thread a scoreboard happens to be on, so"
                        + " it has to be volatile and swapped rather than edited in place")
                .contains("private volatile Map<BoardKind, List<BoardRow>> boards");
        assertThat(source)
                .describedAs("a board handed out has to be one nobody can change under its reader")
                .contains("Map.copyOf(built)");
    }

    @Test
    @DisplayName("the root really builds them, so a clean pass is not a plugin with no boards")
    void therootReallyBuildsThem() throws IOException {
        assertThat(Files.readString(ROOT, StandardCharsets.UTF_8))
                .describedAs("a board nothing ever builds is a board that is always empty, which every test"
                        + " above would happily pass")
                .contains(".rebuild()");
    }
}
