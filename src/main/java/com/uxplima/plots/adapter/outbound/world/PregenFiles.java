package com.uxplima.plots.adapter.outbound.world;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Consumer;

import com.uxplima.plots.application.port.PregenMarks;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;
import org.spongepowered.configurate.loader.HeaderMode;

public final class PregenFiles implements PregenMarks {

    public static final String FILE = "uxmplots-pregen.conf";

    private static final String HEADER = """
            How far uxmPlots has got generating this world ahead of its players.

            One number: how many chunks of the square it has walked. Which chunks those are is worked
            out from the world's own settings, so this file has nothing else in it.

            Delete it to start the walk again. That costs a pass over chunks that already exist, which
            is slow and harmless.
            """;

    private final WorldFolders folders;
    private final Consumer<String> problems;

    public PregenFiles(WorldFolders folders, Consumer<String> problems) {
        this.folders = Objects.requireNonNull(folders, "folders");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    @Override
    public long doneIn(String world) {
        Objects.requireNonNull(world, "world");
        Path file = fileOf(world);
        if (file == null || !Files.isRegularFile(file)) {
            return 0L;
        }
        try {
            return Math.max(
                    0L,
                    HoconConfigurationLoader.builder()
                            .path(file)
                            .build()
                            .load()
                            .node("done")
                            .getLong(0L));
        } catch (ConfigurateException unreadable) {
            problems.accept(world + "'s " + FILE + " could not be read, so it generates ahead from the start"
                    + " again: " + unreadable.getMessage());
            return 0L;
        }
    }

    @Override
    public void remember(String world, long done) {
        Objects.requireNonNull(world, "world");
        Path file = fileOf(world);
        if (file == null) {
            return;
        }
        Path folder = file.getParent();
        if (folder == null || !Files.isDirectory(folder)) {
            return;
        }
        HoconConfigurationLoader loader = HoconConfigurationLoader.builder()
                .path(file)
                .headerMode(HeaderMode.PRESET)
                .defaultOptions(options -> options.header(HEADER))
                .build();
        try {
            CommentedConfigurationNode root = loader.createNode();
            root.node("done").set(done);
            loader.save(root);
        } catch (ConfigurateException unwritable) {
            problems.accept(world + "'s " + FILE + " could not be written: " + unwritable.getMessage());
        }
    }

    private @org.jspecify.annotations.Nullable Path fileOf(String world) {
        if (world.isBlank() || world.contains("/") || world.contains("\\") || world.contains("..")) {
            problems.accept("'" + world + "' is not the name of a world");
            return null;
        }
        return folders.of(world).resolve(FILE);
    }
}
