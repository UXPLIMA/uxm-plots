package com.uxplima.plots.bootstrap;

import java.util.List;
import java.util.Objects;

import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.migration.MigrationResources;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;

/**
 * Brings the schema up to date, and refuses to start when it cannot find one.
 *
 * <p>An empty migration list is a packaging problem and not a state to run with: the resources did not
 * reach the jar, or they landed under a different path. The library reads an empty list as a finished run,
 * so a plugin that shrugs at it enables cleanly, creates no table and fails at the first player. That is
 * exactly what happened to eleven plugins on the first lobby smoke test, and only the one with this guard
 * said so.
 */
public final class SchemaMigrations {

    /** Where the migrations live in the jar. */
    public static final String FOLDER = "db/migration";

    private SchemaMigrations() {}

    /**
     * Apply every migration under the prefix {@code storage} names, and throw when the jar carries none.
     *
     * @return how many were applied
     */
    public static int apply(StorageSettings storage, Database database, ClassLoader loader) {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(database, "database");
        Objects.requireNonNull(loader, "loader");
        List<Migration> migrations = MigrationResources.load(loader, FOLDER);
        if (migrations.isEmpty()) {
            throw new IllegalStateException("This jar carries no schema under " + FOLDER
                    + ". It was built or shaded wrongly, and it must not run: the first write would fail.");
        }
        return storage.migrate(database, migrations, "plot");
    }
}
