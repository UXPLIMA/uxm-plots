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

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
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

    /** What is written first, so a file from a later release is refused rather than misread. */
    private static final int FORMAT = 1;

    private static final String SUFFIX = ".snapshot";

    private final Path folder;

    public SnapshotFiles(Path folder) {
        this.folder = Objects.requireNonNull(folder, "folder");
    }

    /** One snapshot on disk: which plot, when it was taken and how big the file is. */
    public record Stored(PlotId plot, String name, Instant takenAt, long bytes) {}

    /**
     * Write a snapshot, and drop the oldest when there are more than {@code keep}.
     *
     * <p>The cap counts what is on disk rather than what has been taken, so an operator who deletes files
     * by hand gets the room back rather than a count that has drifted.
     *
     * @return the name it was written under
     */
    public String write(PlotId plot, BlockSnapshot snapshot, Instant takenAt, int keep) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(takenAt, "takenAt");
        Path into = folderFor(plot);
        Files.createDirectories(into);
        String name = nameFor(takenAt);
        Path file = into.resolve(name + SUFFIX);
        try (OutputStream out = new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(file)));
                DataOutputStream data = new DataOutputStream(out)) {
            writeTo(data, plot, snapshot, takenAt);
        }
        dropOldest(plot, keep);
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
                found.add(new Stored(plot, name, takenAtOf(name), sizeOf(file)));
            }
        } catch (IOException unreadable) {
            return List.of();
        }
        found.sort(Comparator.comparing(Stored::takenAt).reversed());
        return List.copyOf(found);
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
            return Optional.of(readFrom(data));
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

    private void dropOldest(PlotId plot, int keep) throws IOException {
        if (keep < 1) {
            return;
        }
        List<Stored> held = list(plot);
        for (int index = keep; index < held.size(); index++) {
            Files.deleteIfExists(folderFor(plot).resolve(held.get(index).name() + SUFFIX));
        }
    }

    private static void writeTo(DataOutputStream data, PlotId plot, BlockSnapshot snapshot, Instant takenAt)
            throws IOException {
        data.writeInt(FORMAT);
        data.writeUTF(plot.world());
        data.writeInt(plot.x());
        data.writeInt(plot.z());
        data.writeLong(takenAt.toEpochMilli());
        PlotBounds bounds = snapshot.bounds();
        data.writeInt(bounds.minX());
        data.writeInt(bounds.minZ());
        data.writeInt(bounds.maxX());
        data.writeInt(bounds.maxZ());
        data.writeInt(snapshot.lowestY());
        data.writeInt(snapshot.highestY());
        data.writeInt(snapshot.palette().size());
        for (String material : snapshot.palette()) {
            data.writeUTF(material);
        }
        int[] materials = snapshot.runMaterials();
        int[] lengths = snapshot.runLengths();
        data.writeInt(materials.length);
        for (int index = 0; index < materials.length; index++) {
            data.writeInt(materials[index]);
            data.writeInt(lengths[index]);
        }
    }

    private static BlockSnapshot readFrom(DataInputStream data) throws IOException {
        int format = data.readInt();
        if (format != FORMAT) {
            throw new IOException(
                    "this snapshot was written in format " + format + " and this release reads " + FORMAT);
        }
        data.readUTF();
        data.readInt();
        data.readInt();
        data.readLong();
        PlotBounds bounds = new PlotBounds(data.readInt(), data.readInt(), data.readInt(), data.readInt());
        int lowestY = data.readInt();
        int highestY = data.readInt();
        int paletteSize = data.readInt();
        List<String> palette = new ArrayList<>(paletteSize);
        for (int index = 0; index < paletteSize; index++) {
            palette.add(data.readUTF());
        }
        int runs = data.readInt();
        int[] materials = new int[runs];
        int[] lengths = new int[runs];
        for (int index = 0; index < runs; index++) {
            materials[index] = data.readInt();
            lengths[index] = data.readInt();
        }
        return new BlockSnapshot(bounds, lowestY, highestY, palette, materials, lengths);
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
    private static String nameFor(Instant takenAt) {
        return Long.toString(takenAt.toEpochMilli());
    }

    private static Instant takenAtOf(String name) {
        try {
            return Instant.ofEpochMilli(Long.parseLong(name));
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
