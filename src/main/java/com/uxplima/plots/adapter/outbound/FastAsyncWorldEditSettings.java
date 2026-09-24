package com.uxplima.plots.adapter.outbound;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

import org.bukkit.configuration.file.YamlConfiguration;

/**
 * What FastAsyncWorldEdit's own configuration says about where a player may edit.
 *
 * <p>FastAsyncWorldEdit refuses every edit outside a region a protection plugin has registered with it. This plugin
 * registered none at first, so on a server that ran it with its shipped configuration every edit a player made in a
 * plot world was refused, the player was told nothing, and the console logged "No allowed region" as an error each
 * time. It names the plot a player may build on now. Read so the doctor can say so and name the switch on the day that
 * registration fails.
 */
public final class FastAsyncWorldEditSettings {

    /** Its file, in its own folder beside this plugin's. */
    static final String FILE = "config.yml";

    /** The switch, and what it is when the file does not say. */
    static final String REGION_RESTRICTIONS = "region-restrictions";

    private FastAsyncWorldEditSettings() {}

    /** Whether FastAsyncWorldEdit, configured in {@code folder}, refuses edits outside a region registered with it. */
    public static boolean restrictsToRegions(Path folder) {
        Objects.requireNonNull(folder, "folder");
        Path file = folder.resolve(FILE);
        if (!Files.isRegularFile(file)) {
            // It writes the file on its first start with the switch on, which is what an unread file means too.
            return true;
        }
        return YamlConfiguration.loadConfiguration(file.toFile()).getBoolean(REGION_RESTRICTIONS, true);
    }
}
