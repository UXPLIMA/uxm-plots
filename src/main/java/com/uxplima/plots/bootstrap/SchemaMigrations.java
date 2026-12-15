package com.uxplima.plots.bootstrap;

import java.util.List;
import java.util.Objects;

import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.migration.MigrationResources;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;

public final class SchemaMigrations {

    public static final String FOLDER = "db/migration";

    private SchemaMigrations() {}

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
