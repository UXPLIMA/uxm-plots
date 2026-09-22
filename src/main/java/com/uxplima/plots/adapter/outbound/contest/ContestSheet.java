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

/**
 * Writing one line back into a contest's own file.
 *
 * <p>The file is the contest. {@link com.uxplima.plots.domain.contest.ContestSpec} says so and the in game
 * editor is what would have made that a lie: an editor that kept its answers anywhere else would give an
 * operator two contests, the one they read in the file and the one that runs.
 *
 * <p><b>It reads the file before it writes it, always, and it writes back the very tree it read.</b> That is
 * the whole of this class and it is not a detail. A contest file holds more than this release knows how to
 * edit: the reward ladder, the jury, the categories, the fresh plot pool, and the operator's own comments
 * saying why the judging hours are what they are. An editor that built a fresh tree out of the settings
 * it has buttons for would save a file with everything else gone, and the operator would find out
 * when the contest paid nobody.
 *
 * <p>A key this release has never heard of survives for the same reason, which is what lets a server run a
 * newer file on an older jar for the afternoon it takes to roll a release back.
 *
 * <p>Comments survive where Configurate can carry them, which is the comment written above a key. A comment
 * floating between two blocks belongs to no key and is not carried: that is the loader's limit rather than
 * a choice made here, and it is written down so nobody rediscovers it as a defect.
 *
 * <p>Nothing here throws at a caller. A write that cannot happen is reported and answered {@code false}, and
 * the editor says so rather than telling somebody their change is saved.
 *
 * <p>Every method blocks on a disk. Call them from the async lane.
 */
public final class ContestSheet {

    private static final String SUFFIX = ".conf";

    private final Path folder;
    private final Consumer<String> problems;

    public ContestSheet(Path folder, Consumer<String> problems) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    /**
     * Put {@code value} at {@code path} in the contest {@code id}, and leave every other line of the file
     * as it stands.
     *
     * @return whether the file now holds it
     */
    public boolean write(String id, List<String> path, Object value) {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(value, "value");
        return write(id, Map.of(path, value));
    }

    /**
     * Put several lines into the contest {@code id} in one save, and leave every other line as it stands.
     *
     * <p>Some settings are only readable together. The two shares of a score add up to one, and a file
     * saved between the first and the second write is a file the reader refuses: the contest drops out of
     * the list for as long as the gap lasts, and for good if the second write fails. One save is one file
     * that was either right before or right after.
     *
     * @return whether the file now holds every one of them
     */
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
            // Loaded first and saved back. The tree that goes out is the tree that came in, with these nodes
            // changed, so everything this release does not know about is still in the file afterwards.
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

    /**
     * Take a contest away.
     *
     * <p>The file is the contest, so deleting the file is deleting the contest and there is no row anywhere
     * that outlives it. What was won is not here: an archived build and a result are their own records and
     * this touches neither.
     *
     * @return whether the file is gone
     */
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

    /** Whether there is a file for this contest at all, which is what the editor opens on. */
    public boolean has(String id) {
        Path file = fileOf(Objects.requireNonNull(id, "id"));
        return file != null && Files.isRegularFile(file);
    }

    /**
     * The file a contest id names, or nothing when the id could name a file outside the folder.
     *
     * <p>An id reaches here off a command line. A contest id is a plain name and the reader builds one out
     * of a file name, so anything with a separator or a dot segment in it is not an id of ours: it is
     * somebody asking this class to write into a folder it has no business in. Answered as no such contest
     * rather than as an error, because that is what it is.
     */
    private @org.jspecify.annotations.Nullable Path fileOf(String id) {
        if (id.isBlank() || id.contains("/") || id.contains("\\") || id.contains("..")) {
            problems.accept("'" + id + "' is not the name of a contest file");
            return null;
        }
        return folder.resolve(id + SUFFIX);
    }
}
