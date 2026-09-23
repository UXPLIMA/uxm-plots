package com.uxplima.plots.adapter.outbound.snapshot;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotKind;
import org.jspecify.annotations.NullMarked;

/**
 * Where a plot's snapshots live.
 *
 * <p>Files rather than rows, and that is a decision rather than a convenience. A snapshot of a large plot
 * is megabytes of block data that nothing ever queries: it is written once, read once and deleted. Putting
 * it in a database would make every backup of that database carry it and every query plan work around it,
 * for a thing whose only key is its own name.
 *
 * <p>One folder per plot, named after the plot, and one file per snapshot named after when it was taken. So
 * an operator looking for what a plot used to be finds it by reading the folder, and deleting a plot's
 * history is deleting one folder.
 *
 * <p>The format is its own, deliberately: a version, the plot, the bounds, the palette and the runs, all
 * gzipped. It is not meant to be read by anything else, and the version is the first field so a later
 * release can refuse a file it does not understand rather than reading it wrongly.
 */
@NullMarked
public final class SnapshotFiles {

    private static final String SUFFIX = ".snapshot";

    private final Path folder;

    public SnapshotFiles(Path folder) {
        this.folder = Objects.requireNonNull(folder, "folder");
    }

    /** One snapshot on disk: which plot, when it was taken and how big the file is. */
    public record Stored(PlotId plot, String name, Instant takenAt, long bytes, SnapshotKind kind) {}

    /**
     * Write a snapshot, and drop the oldest when there are more than {@code keep}.
     *
     * <p>The cap counts what is on disk rather than what has been taken, so an operator who deletes files
     * by hand gets the room back rather than a count that has drifted.
     *
     * <p><b>The two kinds are capped apart.</b> Counted together, every picture the plugin takes before
     * writing over a plot costs a picture somebody chose to keep, so a run of resets leaves a folder of
     * pictures of an empty plot and nothing else. The one worth having is the one the cap throws away.
     *
     * @return the name it was written under
     */
    public String write(PlotId plot, BlockSnapshot snapshot, Instant takenAt, SnapshotKind kind, Caps caps)
            throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(takenAt, "takenAt");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(caps, "caps");
        return writing(plot, takenAt, kind, caps, data -> SnapshotFormat.write(data, plot, snapshot, takenAt));
    }

    /**
     * Write a picture of a merged build: every piece of it under one name, in the folder of its root.
     *
     * <p>Named and capped like any other picture, so it lists, ages and drops with the rest.
     *
     * @return the name it was written under
     */
    public String writeSet(PlotId plot, List<BlockSnapshot> pieces, Instant takenAt, SnapshotKind kind, Caps caps)
            throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(pieces, "pieces");
        Objects.requireNonNull(takenAt, "takenAt");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(caps, "caps");
        List<BlockSnapshot> kept = List.copyOf(pieces);
        return writing(plot, takenAt, kind, caps, data -> SnapshotFormat.writeSet(data, plot, kept, takenAt));
    }

    /** What goes into the file, which is the only part a single picture and a set do differently. */
    @FunctionalInterface
    private interface Body {
        void writeTo(DataOutputStream data) throws IOException;
    }

    private String writing(PlotId plot, Instant takenAt, SnapshotKind kind, Caps caps, Body body) throws IOException {
        Path into = folderFor(plot);
        Files.createDirectories(into);
        String name = nameFor(takenAt, kind);
        Path file = into.resolve(name + SUFFIX);
        try (OutputStream out = new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(file)));
                DataOutputStream data = new DataOutputStream(out)) {
            body.writeTo(data);
        }
        dropOldest(plot, kind, caps.forKind(kind));
        return name;
    }

    /** Every snapshot this plot has, newest first. */
    public List<Stored> list(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        Path into = folderFor(plot);
        if (!Files.isDirectory(into)) {
            return List.of();
        }
        List<Stored> found = new ArrayList<>();
        try (java.util.stream.Stream<Path> files = Files.list(into)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(SUFFIX)).toList()) {
                String name = file.getFileName().toString();
                name = name.substring(0, name.length() - SUFFIX.length());
                found.add(new Stored(plot, name, takenAtOf(name), sizeOf(file), SnapshotKind.of(name)));
            }
        } catch (IOException unreadable) {
            return List.of();
        }
        found.sort(Comparator.comparing(Stored::takenAt).reversed());
        return List.copyOf(found);
    }

    /**
     * Every piece of a picture, one for a picture of a single plot.
     *
     * @return empty when there is no picture of that name
     */
    public Optional<List<BlockSnapshot>> readSet(PlotId plot, String name) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(name, "name");
        Path file = folderFor(plot).resolve(name + SUFFIX);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try (InputStream in = new GZIPInputStream(new BufferedInputStream(Files.newInputStream(file)));
                DataInputStream data = new DataInputStream(in)) {
            return Optional.of(SnapshotFormat.readSet(data));
        }
    }

    /** Read one back, or empty when there is no such file or it is not one of ours. */
    public Optional<BlockSnapshot> read(PlotId plot, String name) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(name, "name");
        Path file = folderFor(plot).resolve(name + SUFFIX);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try (InputStream in = new GZIPInputStream(new BufferedInputStream(Files.newInputStream(file)));
                DataInputStream data = new DataInputStream(in)) {
            return Optional.of(SnapshotFormat.read(data));
        }
    }

    /** Take every snapshot of a plot away, which is what deleting a plot's history is. */
    public void forget(PlotId plot) throws IOException {
        Path into = folderFor(plot);
        if (!Files.isDirectory(into)) {
            return;
        }
        try (java.util.stream.Stream<Path> files = Files.list(into)) {
            for (Path file : files.toList()) {
                Files.deleteIfExists(file);
            }
        }
        Files.deleteIfExists(into);
    }

    /**
     * Drop the oldest of one kind, and never look at the other.
     *
     * <p>Only the side that has just grown. A write is one new file, and walking the other side here
     * would be a cap enforcing itself at a moment nothing about it had changed.
     *
     * <p>The side and not the kind. A scheduled picture and a forced one are both the plugin taking one on
     * its own, and they share their room: two buckets would double the disk an operator pays for and
     * neither would protect anything the other did not.
     */
    private void dropOldest(PlotId plot, SnapshotKind kind, int keep) throws IOException {
        if (keep < 1) {
            return;
        }
        List<Stored> held = new ArrayList<>();
        for (Stored stored : list(plot)) {
            if (stored.kind().automatic() == kind.automatic()) {
                held.add(stored);
            }
        }
        for (int index = keep; index < held.size(); index++) {
            Files.deleteIfExists(folderFor(plot).resolve(held.get(index).name() + SUFFIX));
        }
    }

    /**
     * How many of each kind one plot keeps.
     *
     * <p>One value carried together rather than two arguments at every call site, because the pair is one
     * decision and a caller that passed them the wrong way round would quietly keep five forced pictures
     * and one of the build.
     *
     * @param taken how many pictures somebody asked for
     * @param automatic how many the plugin keeps of its own, scheduled and forced together
     */
    public record Caps(int taken, int automatic) {

        int forKind(SnapshotKind kind) {
            return kind.automatic() ? automatic : taken;
        }
    }

    private Path folderFor(PlotId plot) {
        return folder.resolve(plot.asFileName());
    }

    /**
     * What a snapshot is called.
     *
     * <p>The time it was taken, written so that sorting the names sorts them by age, and with nothing in it
     * a file system objects to.
     */
    private static String nameFor(Instant takenAt, SnapshotKind kind) {
        return takenAt.toEpochMilli() + "-" + kind.id();
    }

    /**
     * When a picture was taken, read out of its name.
     *
     * <p>The name is the record. A kind written into the file as well would be a second copy that has to
     * agree with the first, and a file an operator renamed would then hold two answers.
     */
    private static Instant takenAtOf(String name) {
        int mark = name.indexOf('-');
        try {
            return Instant.ofEpochMilli(Long.parseLong(mark < 0 ? name : name.substring(0, mark)));
        } catch (NumberFormatException notOurs) {
            return Instant.EPOCH;
        }
    }

    private static long sizeOf(Path file) {
        try {
            return Files.size(file);
        } catch (IOException unreadable) {
            return 0L;
        }
    }
}
