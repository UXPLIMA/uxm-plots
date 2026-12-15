package com.uxplima.plots.adapter.outbound.world;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;
import org.spongepowered.configurate.loader.HeaderMode;

public final class WorldShapes {

    public static final String FILE = "uxmplots-world.conf";

    private static final String HEADER = """
            This is what uxmPlots generated this world with. It is written once, when the world is
            first seen, and it is read on every start.

            Do not edit it. It is not a setting: it is a note of what is already in the ground. The
            settings live in the plugin's own worlds/ folder, and the plugin refuses a change to any
            of the lines below because changing them moves every plot boundary off the walls that
            mark it. A different plot size needs a new world.

            Delete this file only if you have deleted the world's region files as well.
            """;

    private final WorldFolders folders;
    private final Consumer<String> problems;

    public WorldShapes(WorldFolders folders, Consumer<String> problems) {
        this.folders = Objects.requireNonNull(folders, "folders");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    public PlotWorldSpec settle(PlotWorldSpec fromFile) {
        Objects.requireNonNull(fromFile, "fromFile");
        Path folder = folders.of(fromFile.world());
        if (!Files.isDirectory(folder)) {
            return fromFile;
        }
        Path record = folder.resolve(FILE);
        if (!Files.isRegularFile(record)) {
            remember(record, fromFile);
            return fromFile;
        }
        Optional<PlotWorldSpec.Shape> generated = read(record, fromFile.world());
        if (generated.isEmpty()) {
            return fromFile;
        }
        List<String> changed = ShapeCodec.differences(generated.get(), fromFile.shape());
        if (changed.isEmpty()) {
            return fromFile;
        }
        problems.accept("the world " + fromFile.world() + " is already generated, so " + String.join(", ", changed)
                + " cannot change: the walls, the roads and every claim are already in the ground where the"
                + " old numbers put them. The world keeps running on what it was generated with. A different"
                + " size needs a new world.");
        return fromFile.withShape(generated.get());
    }

    private Optional<PlotWorldSpec.Shape> read(Path file, String world) {
        try {
            return Optional.of(ShapeCodec.read(
                    HoconConfigurationLoader.builder().path(file).build().load()));
        } catch (ConfigurateException unreadable) {
            problems.accept(world + "'s " + FILE + " could not be read: " + unreadable.getMessage());
        } catch (IllegalArgumentException wrong) {
            problems.accept(world + "'s " + FILE + " does not describe a world we can generate: " + wrong.getMessage());
        }
        return Optional.empty();
    }

    private void remember(Path file, PlotWorldSpec spec) {
        HoconConfigurationLoader loader = HoconConfigurationLoader.builder()
                .path(file)
                .headerMode(HeaderMode.PRESET)
                .defaultOptions(options -> options.header(HEADER))
                .build();
        try {
            CommentedConfigurationNode root = loader.createNode();
            ShapeCodec.write(root, spec.shape());
            loader.save(root);
        } catch (ConfigurateException unwritable) {
            problems.accept("the world " + spec.world() + " could not be given its " + FILE + ", so a change to"
                    + " its size would not be noticed: " + unwritable.getMessage());
        }
    }
}
