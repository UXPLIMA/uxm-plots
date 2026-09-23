package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * No window draws the same tile on two of its items.
 *
 * <p>The scorecard's note for a jury member borrowed the send button's tile, so a juror saw "Send the card" twice, and
 * the one on the book did nothing when clicked. Two items that say the same thing are either one button drawn twice or
 * a note that says the wrong thing.
 */
final class NoWindowDrawsOneTileTwiceTest {

    private static final Path MENUS = Path.of("src", "main", "resources", "menus");

    private static final Pattern TILE = Pattern.compile("\"tile:[a-z]+ @([a-z0-9._%-]+)");

    @Test
    @DisplayName("every tile a window names is drawn by one item of it")
    void everyTileOnce() throws IOException {
        List<String> twice = new ArrayList<>();
        int windows = 0;
        try (Stream<Path> files = Files.list(MENUS)) {
            for (Path window :
                    files.filter(path -> path.toString().endsWith(".conf")).toList()) {
                windows++;
                List<String> tiles = new ArrayList<>();
                for (String line : Files.readAllLines(window, StandardCharsets.UTF_8)) {
                    if (line.strip().startsWith("#")) {
                        continue;
                    }
                    Matcher tile = TILE.matcher(line);
                    while (tile.find()) {
                        if (tiles.contains(tile.group(1))) {
                            twice.add(window.getFileName() + ": " + tile.group(1));
                        }
                        tiles.add(tile.group(1));
                    }
                }
            }
        }

        assertThat(windows).describedAs("a scan over no window proves nothing").isGreaterThan(10);
        assertThat(twice).isEmpty();
    }
}
