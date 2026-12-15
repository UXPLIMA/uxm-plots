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

@NullMarked
public final class SnapshotFiles {

    private static final String SUFFIX = ".snapshot";

    private final Path folder;

    public SnapshotFiles(Path folder) {
        this.folder = Objects.requireNonNull(folder, "folder");
    }

    public record Stored(PlotId plot, String name, Instant takenAt, long bytes, SnapshotKind kind) {}

    public String write(PlotId plot, BlockSnapshot snapshot, Instant takenAt, SnapshotKind kind, Caps caps)
            throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(takenAt, "takenAt");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(caps, "caps");
        return writing(plot, takenAt, kind, caps, data -> SnapshotFormat.write(data, plot, snapshot, takenAt));
    }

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

    public record Caps(int taken, int automatic) {

        int forKind(SnapshotKind kind) {
            return kind.automatic() ? automatic : taken;
        }
    }

    private Path folderFor(PlotId plot) {
        return folder.resolve(plot.asFileName());
    }

    private static String nameFor(Instant takenAt, SnapshotKind kind) {
        return takenAt.toEpochMilli() + "-" + kind.id();
    }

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
