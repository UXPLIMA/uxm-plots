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

@NullMarked
public final class ArchiveFiles {

    private final SnapshotFiles files;

    public ArchiveFiles(Path folder) {
        this.files = new SnapshotFiles(Objects.requireNonNull(folder, "folder"));
    }

    public String keep(PlotId plot, BlockSnapshot snapshot, Instant when) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(when, "when");
        return files.write(plot, snapshot, when, SnapshotKind.TAKEN, new SnapshotFiles.Caps(0, 0));
    }

    public String keepSet(PlotId plot, List<BlockSnapshot> pieces, Instant when) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(pieces, "pieces");
        Objects.requireNonNull(when, "when");
        return files.writeSet(plot, pieces, when, SnapshotKind.TAKEN, new SnapshotFiles.Caps(0, 0));
    }

    public Optional<List<BlockSnapshot>> readSet(PlotId plot, String name) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(name, "name");
        return files.readSet(plot, name);
    }

    public Optional<BlockSnapshot> read(PlotId plot, String name) throws IOException {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(name, "name");
        return files.read(plot, name);
    }
}
