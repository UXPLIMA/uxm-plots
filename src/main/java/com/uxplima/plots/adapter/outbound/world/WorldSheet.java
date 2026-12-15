package com.uxplima.plots.adapter.outbound.world;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

public final class WorldSheet {

    private static final String SUFFIX = ".conf";

    private final Path folder;
    private final Consumer<String> problems;

    public WorldSheet(Path folder, Consumer<String> problems) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    public boolean write(String world, List<String> path, Object value) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(value, "value");
        if (path.isEmpty()) {
            throw new IllegalArgumentException("a world setting is written at some path, and this names none");
        }
        Path file = fileOf(world);
        if (file == null || !Files.isRegularFile(file)) {
            problems.accept("there is no world file called " + world + SUFFIX + ", so nothing was written");
            return false;
        }
        HoconConfigurationLoader loader =
                HoconConfigurationLoader.builder().path(file).build();
        try {
            CommentedConfigurationNode root = loader.load();
            root.node(path.toArray()).set(value);
            loader.save(root);
            return true;
        } catch (ConfigurateException unwritable) {
            problems.accept(world + SUFFIX + " could not be written: " + unwritable.getMessage());
            return false;
        }
    }

    public boolean has(String world) {
        Path file = fileOf(Objects.requireNonNull(world, "world"));
        return file != null && Files.isRegularFile(file);
    }

    private @org.jspecify.annotations.Nullable Path fileOf(String world) {
        if (world.isBlank() || world.contains("/") || world.contains("\\") || world.contains("..")) {
            problems.accept("'" + world + "' is not the name of a world file");
            return null;
        }
        return folder.resolve(world + SUFFIX);
    }
}
