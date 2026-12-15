package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;

import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
public final class FastAsyncWorldEditRegions {

    static final String PLUGIN = "FastAsyncWorldEdit";

    static final String MASKS = "com.uxplima.plots.adapter.inbound.fawe.PlotMasks";

    public static final String NODE = "fawe.uxmplots";

    private FastAsyncWorldEditRegions() {}

    public static Optional<AutoCloseable> install(EditRegions regions, PluginManager plugins, Logger log) {
        Objects.requireNonNull(regions, "regions");
        Objects.requireNonNull(log, "log");
        if (!plugins.isPluginEnabled(PLUGIN)) {
            return Optional.empty();
        }
        AutoCloseable masks;
        try {
            masks = (AutoCloseable) Class.forName(MASKS, true, FastAsyncWorldEditRegions.class.getClassLoader())
                    .getMethod("install", EditRegions.class)
                    .invoke(null, regions);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException failure) {
            log.warn(
                    "Could not name the plots to FastAsyncWorldEdit, so with region-restrictions on it refuses every"
                            + " edit in a plot world",
                    failure);
            return Optional.empty();
        }
        boolean declared = plugins.getPermission(NODE) == null;
        if (declared) {
            plugins.addPermission(new Permission(
                    NODE, "Edit with FastAsyncWorldEdit inside the plot you may build on", PermissionDefault.TRUE));
        }
        return Optional.of(() -> {
            masks.close();
            if (declared) {
                plugins.removePermission(NODE);
            }
        });
    }
}
