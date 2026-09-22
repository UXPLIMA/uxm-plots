package com.uxplima.plots.adapter.outbound.snapshot;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import org.jspecify.annotations.NullMarked;

/**
 * How a saved block area is written to disk and read back.
 *
 * <p>A version, where it came from, the bounds, the palette and the runs, all gzipped by whoever opens the
 * stream. It is not meant to be read by anything else, and the version is the first field so a later
 * release can refuse a file it does not understand rather than reading it wrongly.
 *
 * <p>Its own class because three things write it now: a plot's own snapshots, the archive of what won a
 * contest, and the templates. Three copies of a binary format is three chances for one of them to add a
 * field and leave the other two reading the file crooked, and the failure would be silent: a file written
 * by one and read by another comes back as blocks in the wrong places rather than as an error.
 */
@NullMarked
final class SnapshotFormat {

    /** What is written first, so a file from a later release is refused rather than misread. */
    private static final int FORMAT = 1;

    private SnapshotFormat() {}

    static void write(DataOutputStream data, PlotId plot, BlockSnapshot snapshot, Instant takenAt) throws IOException {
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

    static BlockSnapshot read(DataInputStream data) throws IOException {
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
}
