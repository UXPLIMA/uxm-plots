package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.papermc.paper.plugin.loader.PluginLoader;

import com.uxplima.uxmlib.config.HoconConfig;
import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.migration.MigrationResources;
import com.uxplima.uxmlib.storage.sql.Backend;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The store can be pointed at any backend an operator names, and two copies of it can share one database.
 *
 * <p>The storage tests prove the SQL on every backend. These prove the three things they cannot see: that the
 * server is told to fetch the drivers it does not carry, that the shipped file is the named form and not a URL,
 * and that no table or index escapes the operator's prefix, which is what lets two schemas share a database.
 */
final class StoreRunsOnEveryBackendTest {

    private static final Pattern NAMED = Pattern.compile(
            "(?i)\\b(?:CREATE\\s+TABLE(?:\\s+IF\\s+NOT\\s+EXISTS)?|ALTER\\s+TABLE|CREATE\\s+(?:UNIQUE\\s+)?INDEX"
                    + "|\\bON|INSERT\\s+INTO|UPDATE|DELETE\\s+FROM|REFERENCES|DROP\\s+TABLE(?:\\s+IF\\s+EXISTS)?"
                    + "|DROP\\s+INDEX(?:\\s+IF\\s+EXISTS)?)\\s+([A-Za-z_{][A-Za-z0-9_{}]*+)(?!\\.)");

    @Test
    @DisplayName("the plugin's loader asks the server for the drivers it does not carry")
    void theLoaderFetchesTheDrivers() throws Exception {
        String descriptor = resource("paper-plugin.yml");
        Matcher loader = Pattern.compile("(?m)^loader:\\s*(\\S+)").matcher(descriptor);

        assertThat(loader.find()).as("paper-plugin.yml names a loader").isTrue();
        assertThat(PluginLoader.class.isAssignableFrom(Class.forName(loader.group(1))))
                .isTrue();
    }

    @Test
    @DisplayName("the shipped storage block names a backend and a prefix, and no URL")
    void theShippedBlockIsTheNamedForm(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("config.conf");
        Files.writeString(file, resource("config.conf"), StandardCharsets.UTF_8);
        HoconConfig config = HoconConfig.load(file);

        StorageSettings settings = StorageSettings.read(config, "storage", "unused.db", "unused_");

        assertThat(settings.backend()).isEqualTo(Backend.SQLITE);
        assertThat(settings.tablePrefix()).isNotEmpty().isNotEqualTo("unused_");
        assertThat(settings.file()).isNotEqualTo("unused.db");
        assertThat(config.getString("storage.jdbc-url")).isEmpty();
    }

    @Test
    @DisplayName("every table and index a migration names carries the operator's prefix")
    void everyNameCarriesThePrefix() {
        List<String> bare = new ArrayList<>();
        for (Migration migration : MigrationResources.loadRequired(getClass().getClassLoader(), "db/migration")) {
            Matcher named = NAMED.matcher(withoutComments(migration.sql()));
            while (named.find()) {
                if (!named.group(1).startsWith(Migration.PREFIX_MARK)) {
                    bare.add("V" + migration.version() + ": " + named.group(1));
                }
            }
        }

        assertThat(bare)
                .describedAs("a name without {prefix} is shared by every copy in a database, so the second clashes")
                .isEmpty();
    }

    private static String withoutComments(String sql) {
        return sql.replaceAll("(?m)--.*$", "");
    }

    private static String resource(String name) throws IOException {
        try (InputStream in = Objects.requireNonNull(
                StoreRunsOnEveryBackendTest.class.getClassLoader().getResourceAsStream(name), name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
