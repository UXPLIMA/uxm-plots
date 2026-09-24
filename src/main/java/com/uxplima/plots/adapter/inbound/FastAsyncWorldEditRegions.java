package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;

import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Registering {@link EditRegions} with FastAsyncWorldEdit, when it is running.
 *
 * <p>The half that speaks FastAsyncWorldEdit's types is compiled on its own and built here by name, so a server
 * without FastAsyncWorldEdit never links one of them.
 *
 * <p>FastAsyncWorldEdit asks a player for {@code fawe.<key>} before it asks a registered plugin for their region, and
 * it declares that node only for the plugins it knows. So this plugin declares its own, granted to everybody: the
 * region it names is the plot a player may build on anyway. An operator who wants a player held off every editor
 * takes the node away.
 */
@NullMarked
public final class FastAsyncWorldEditRegions {

    /** The plugin, by the name the server gives it. */
    static final String PLUGIN = "FastAsyncWorldEdit";

    /** The half that compiles against it, built by name. */
    static final String MASKS = "com.uxplima.plots.adapter.inbound.fawe.PlotMasks";

    /** The node FastAsyncWorldEdit asks for, which is its prefix and the key the masks register under. */
    public static final String NODE = "fawe.uxmplots";

    private FastAsyncWorldEditRegions() {}

    /**
     * Register, and hand back what takes it off again.
     *
     * <p>Nothing when FastAsyncWorldEdit is not running, or when its half cannot be built, which is said in the
     * console: a server that goes on refusing every edit ought to know why.
     */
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
