package com.uxplima.plots.adapter.outbound.snapshot;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotKind;
import org.jspecify.annotations.NullMarked;

/**
 * Where a winning build lives, which is not where a plot's snapshots live.
 *
 * <p>Two things separate this from {@link SnapshotFiles}, and both of them are the point.
 *
 * <p>It is a different folder. A plot's history is deleted by deleting the plot's folder, and that happens
 * when a plot is abandoned, taken back or reset by staff. An archive under that root would be deleted by
 * the same line, and nothing would say so.
 *
 * <p>Nothing is ever dropped. A plot keeps the last few snapshots and the oldest falls off, which on a
 * plot somebody keeps building on is exactly the one worth keeping: the build that won.
 *
 * <p>And there is no way to delete. Not a method nobody calls, not a method behind a permission: there is
 * no method. An archive with a delete is a history, and a history is something an argument can be won by
 * editing.
 */
@NullMarked
public final class ArchiveFiles {

    /**
     * The same on-disk writer, rooted somewhere else and told to drop nothing.
     *
     * <p>Wrapped rather than extended, so the only two verbs this class has are the two below. A caller
     * that held the writer directly could reach {@code forget}, and the whole value of this class is that
     * nobody can.
     */
    private final SnapshotFiles files;

    public ArchiveFiles(Path folder) {
        this.files = new SnapshotFiles(Objects.requireNonNull(folder, "folder"));
    }

    /**
     * Keep a build, and say what it is called on disk.
     *
     * <p>Both caps are zero, which is what tells the writer to drop nothing. Every other caller passes
     * numbers and loses its oldest file; this one is the reason they are parameters.
     *
     * <p>Kept as a picture somebody asked for, because it is: a contest entry is a build a person chose to
     * keep forever, and nothing automatic may ever come near it.
     */
    public String keep(PlotId plot, BlockSnapshot snapshot, Instant when) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(when, "when");
        return files.write(plot, snapshot, when, SnapshotKind.TAKEN, new SnapshotFiles.Caps(0, 0));
    }

    /**
     * Keep a merged build: every piece of it under one name, dropping nothing, as a single build is kept.
     */
    public String keepSet(PlotId plot, List<BlockSnapshot> pieces, Instant when) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(pieces, "pieces");
        Objects.requireNonNull(when, "when");
        return files.writeSet(plot, pieces, when, SnapshotKind.TAKEN, new SnapshotFiles.Caps(0, 0));
    }

    /** Every piece of a kept build, one for a build of one plot, or empty when the file has gone. */
    public Optional<List<BlockSnapshot>> readSet(PlotId plot, String name) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(name, "name");
        return files.readSet(plot, name);
    }

    /** Read one back, or empty when the file has gone from under us. */
    public Optional<BlockSnapshot> read(PlotId plot, String name) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(name, "name");
        return files.read(plot, name);
    }
}
