package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;

import com.uxplima.uxmlib.menu.spec.MenuSpecLoader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every field on every item of a shipped window is one the menu engine reads.
 *
 * <p>Since uxmLib 0.141.0 the loader names an item field nobody reads, and still loads the item. A mistyped
 * {@code materail} drew stone and a {@code placeholders} block on an item was ignored, and neither said anything. An
 * operator copies these files to write their own, so a field the engine ignores here is one they would copy too.
 *
 * <p>{@code editors/} is left out: an editor layout is read by a loader of its own, in a grammar of its own.
 */
final class EveryWindowFieldIsReadTest {

    private static final Path MENUS = Path.of("src", "main", "resources", "menus");

    @Test
    @DisplayName("no item of a shipped window carries a field the engine never reads")
    void everyItemFieldIsRead() throws IOException {
        List<String> unread = Collections.synchronizedList(new ArrayList<>());
        Handler listening = new Handler() {
            @Override
            public void publish(LogRecord record) {
                String said = record.getMessage();
                if (said != null && said.contains("has no field")) {
                    unread.add(said);
                }
            }

            @Override
            public void flush() {}

            @Override
            public void close() {}
        };
        Logger root = Logger.getLogger("");
        root.addHandler(listening);
        int loaded = 0;
        try (Stream<Path> files = Files.list(MENUS)) {
            for (Path window :
                    files.filter(path -> path.toString().endsWith(".conf")).toList()) {
                new MenuSpecLoader().parse(Files.readString(window, StandardCharsets.UTF_8));
                loaded++;
            }
        } finally {
            root.removeHandler(listening);
        }

        assertThat(loaded)
                .describedAs("this plugin ships a dozen windows; loading none proves nothing")
                .isGreaterThan(10);
        assertThat(unread).isEmpty();
    }
}
