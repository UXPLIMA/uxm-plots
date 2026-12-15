package com.uxplima.plots.adapter.outbound;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

import org.bukkit.configuration.file.YamlConfiguration;

public final class FastAsyncWorldEditSettings {

    static final String FILE = "config.yml";

    static final String REGION_RESTRICTIONS = "region-restrictions";

    private FastAsyncWorldEditSettings() {}

    public static boolean restrictsToRegions(Path folder) {
        Objects.requireNonNull(folder, "folder");
        Path file = folder.resolve(FILE);
        if (!Files.isRegularFile(file)) {
            return true;
        }
        return YamlConfiguration.loadConfiguration(file.toFile()).getBoolean(REGION_RESTRICTIONS, true);
    }
}
