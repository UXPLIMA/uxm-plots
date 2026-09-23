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

/**
 * How far each world has got with generating ahead, kept in the world's own folder.
 *
 * <p>Beside the shape record and for the same reason: the mark is about the ground, so it travels with the
 * ground. An operator who copies a world to another server copies how far it was generated, and a world
 * restored from a backup is restored with the mark it was backed up on. A row in our database would have
 * been right on one server and wrong the moment anybody moved anything.
 *
 * <p>A mark that cannot be read is no mark at all, and the run starts again. That costs a walk over chunks
 * that are already there, which load in an instant, and it is the only safe answer: a number we guessed at
 * would leave a band of the world ungenerated with nothing saying so.
 *
 * <p>Both methods block on a disk. Call them from the async lane.
 */
public final class PregenFiles implements PregenMarks {

    /** What the mark is called, inside the world's own folder. */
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

    /** @param folders where each world keeps its files, which is the server's answer and not ours */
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
            // The world has no folder, so it has not been generated and there is nothing to mark.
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
            // Said once and not refused. A mark that cannot be written costs a restart its progress and
            // nothing else, and stopping the run over it would cost the world the whole job.
            problems.accept(world + "'s " + FILE + " could not be written: " + unwritable.getMessage());
        }
    }

    /** The file a world name points at, or nothing when the name could point outside the server's worlds. */
    private @org.jspecify.annotations.Nullable Path fileOf(String world) {
        if (world.isBlank() || world.contains("/") || world.contains("\\") || world.contains("..")) {
            problems.accept("'" + world + "' is not the name of a world");
            return null;
        }
        return folders.of(world).resolve(FILE);
    }
}
