package com.uxplima.plots.adapter.outbound.contest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

public final class ContestSheet {

    private static final String SUFFIX = ".conf";

    private final Path folder;
    private final Consumer<String> problems;

    public ContestSheet(Path folder, Consumer<String> problems) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    public boolean write(String id, List<String> path, Object value) {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(value, "value");
        return write(id, Map.of(path, value));
    }

    public boolean write(String id, Map<List<String>, Object> lines) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(lines, "lines");
        if (lines.isEmpty() || lines.keySet().stream().anyMatch(List::isEmpty)) {
            throw new IllegalArgumentException("a contest setting is written at some path, and this names none");
        }
        Path file = fileOf(id);
        if (file == null || !Files.isRegularFile(file)) {
            problems.accept("there is no contest file called " + id + SUFFIX + ", so nothing was written");
            return false;
        }
        HoconConfigurationLoader loader =
                HoconConfigurationLoader.builder().path(file).build();
        try {
            CommentedConfigurationNode root = loader.load();
            for (Map.Entry<List<String>, Object> line : lines.entrySet()) {
                root.node(line.getKey().toArray()).set(line.getValue());
            }
            loader.save(root);
            return true;
        } catch (ConfigurateException unwritable) {
            problems.accept(id + SUFFIX + " could not be written: " + unwritable.getMessage());
            return false;
        }
    }

    public boolean delete(String id) {
        Objects.requireNonNull(id, "id");
        Path file = fileOf(id);
        if (file == null) {
            return false;
        }
        try {
            return Files.deleteIfExists(file);
        } catch (IOException undeletable) {
            problems.accept(id + SUFFIX + " could not be deleted: " + undeletable.getMessage());
            return false;
        }
    }

    public boolean has(String id) {
        Path file = fileOf(Objects.requireNonNull(id, "id"));
        return file != null && Files.isRegularFile(file);
    }

    private @org.jspecify.annotations.Nullable Path fileOf(String id) {
        if (id.isBlank() || id.contains("/") || id.contains("\\") || id.contains("..")) {
            problems.accept("'" + id + "' is not the name of a contest file");
            return null;
        }
        return folder.resolve(id + SUFFIX);
    }
}
