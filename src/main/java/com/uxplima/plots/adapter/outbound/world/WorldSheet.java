package com.uxplima.plots.adapter.outbound.world;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Writing one line back into a plot world's own file.
 *
 * <p><b>It reads the file before it writes it, and it writes back the very tree it read.</b> A world file
 * holds more than the editor has buttons for: the flag defaults, the flags a plot may not change, the
 * per-type entity caps and the operator's own notes about why the ground is what it is. An editor that
 * built a fresh tree out of the nine settings it knows would drop all of them in one click, on a file that
 * still parses.
 *
 * <p><b>There is no way to delete a world from here, and that is a decision rather than an omission.</b>
 * Deleting a world's file does not delete the world. It makes the plugin forget a world that is still on
 * the disk with everybody's builds in it, while every claim in the database goes on naming it. The
 * operator would be left with a world nothing manages and no obvious way back, from one button. A world
 * goes away by the operator deleting the world, which is a thing they do with the server stopped and their
 * hands on the files.
 *
 * <p>The settled part of a world cannot be written here either, and nothing stops that at this level
 * because nothing needs to: {@link WorldShapes} refuses a shape that disagrees with the ground whoever
 * wrote it, a text editor and a window alike. What the editor does is not offer the buttons, so nobody is
 * invited to make a change that would only be refused.
 *
 * <p>Every method blocks on a disk. Call them from the async lane.
 */
public final class WorldSheet {

    private static final String SUFFIX = ".conf";

    private final Path folder;
    private final Consumer<String> problems;

    public WorldSheet(Path folder, Consumer<String> problems) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    /**
     * Put {@code value} at {@code path} in the world {@code world}, and leave every other line as it is.
     *
     * @return whether the file now holds it
     */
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
            // Loaded first and saved back. The tree that goes out is the tree that came in, with one node
            // changed, so everything this release does not know about is still in the file afterwards.
            CommentedConfigurationNode root = loader.load();
            root.node(path.toArray()).set(value);
            loader.save(root);
            return true;
        } catch (ConfigurateException unwritable) {
            problems.accept(world + SUFFIX + " could not be written: " + unwritable.getMessage());
            return false;
        }
    }

    /** Whether there is a file for this world at all, which is what the editor opens on. */
    public boolean has(String world) {
        Path file = fileOf(Objects.requireNonNull(world, "world"));
        return file != null && Files.isRegularFile(file);
    }

    /**
     * The file a world name points at, or nothing when the name could point outside the folder.
     *
     * <p>A name reaches here off a command line. A world file is named after its world and the reader
     * builds the name out of the file name, so anything with a separator or a dot segment in it is not a
     * world of ours: it is somebody asking this class to write into a folder it has no business in.
     */
    private @org.jspecify.annotations.Nullable Path fileOf(String world) {
        if (world.isBlank() || world.contains("/") || world.contains("\\") || world.contains("..")) {
            problems.accept("'" + world + "' is not the name of a world file");
            return null;
        }
        return folder.resolve(world + SUFFIX);
    }
}
