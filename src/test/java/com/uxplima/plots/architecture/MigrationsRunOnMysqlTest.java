package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every migration has to run on MySQL as well as on SQLite and MariaDB, and MySQL has no {@code CREATE INDEX IF NOT
 * EXISTS}.
 *
 * <p>SQLite and MariaDB accept it, so every test passed while a server on MySQL could not start: the schema stopped at
 * the first guarded index with a syntax error. The runner applies each version once and keeps a record of it, so the
 * guard buys nothing and a plain {@code CREATE INDEX} is right everywhere. Found by replaying the migrations on a
 * MySQL 8.4 container on 2026-10-23.
 */
final class MigrationsRunOnMysqlTest {

    private static final Path MIGRATIONS = Path.of("src", "main", "resources", "db", "migration");

    @Test
    @DisplayName("no migration creates an index with IF NOT EXISTS, which MySQL refuses")
    void noIndexIsGuarded() throws IOException {
        try (Stream<Path> files = Files.list(MIGRATIONS)) {
            List<Path> sql =
                    files.filter(path -> path.toString().endsWith(".sql")).toList();
            assertThat(sql).isNotEmpty();
            for (Path file : sql) {
                String text = Files.readString(file, StandardCharsets.UTF_8)
                        .toUpperCase(Locale.ROOT)
                        .replaceAll("\\s+", " ");
                assertThat(text).describedAs(file.getFileName().toString()).doesNotContain("INDEX IF NOT EXISTS");
            }
        }
    }
}
