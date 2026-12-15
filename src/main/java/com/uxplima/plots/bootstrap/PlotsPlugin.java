package com.uxplima.plots.bootstrap;

import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

import org.bstats.bukkit.Metrics;
import org.jspecify.annotations.Nullable;

public final class PlotsPlugin extends JavaPlugin {

    private static final int METRICS_ID = 34255;

    private @Nullable PluginModule module;

    @Override
    public void onLoad() {
        module = new PluginModule(this);
    }

    @Override
    public void onEnable() {
        PluginModule wired = module;
        if (wired == null) {
            wired = new PluginModule(this);
            module = wired;
        }
        wired.wire();
        startMetrics();
    }

    @Override
    public @Nullable ChunkGenerator getDefaultWorldGenerator(String worldName, @Nullable String id) {
        PluginModule built = module;
        return built == null ? null : built.generatorFor(worldName).orElse(null);
    }

    @Override
    public @Nullable BiomeProvider getDefaultBiomeProvider(String worldName, @Nullable String id) {
        return null;
    }

    @Override
    public void onDisable() {
        if (module != null) {
            module.shutdown();
            module = null;
        }
    }

    private void startMetrics() {
        if (METRICS_ID <= 0) {
            return;
        }
        new Metrics(this, METRICS_ID);
    }
}
