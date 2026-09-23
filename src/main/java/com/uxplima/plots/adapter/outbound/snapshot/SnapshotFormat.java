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

    /**
     * The format of a set: one header, then several pieces.
     *
     * <p>A merged build is its squares, the roads between them and the crossings where four meet, and a
     * rectangle round it is no answer because a merge may be an L and the rectangle round an L holds a square
     * that is somebody else's. So a picture of one is a set of rectangles under one name. A file of the first
     * format still reads, as a set of one.
     */
    private static final int SET = 2;

    private SnapshotFormat() {}

    static void write(DataOutputStream data, PlotId plot, BlockSnapshot snapshot, Instant takenAt) throws IOException {
        data.writeInt(FORMAT);
        header(data, plot, takenAt);
        piece(data, snapshot);
    }

    /** Several pieces under one header, which is a picture of a merged build. */
    static void writeSet(DataOutputStream data, PlotId plot, List<BlockSnapshot> pieces, Instant takenAt)
            throws IOException {
        if (pieces.isEmpty()) {
            throw new IllegalArgumentException("a set of no pieces is a picture of nothing");
        }
        data.writeInt(SET);
        header(data, plot, takenAt);
        data.writeInt(pieces.size());
        for (BlockSnapshot snapshot : pieces) {
            piece(data, snapshot);
        }
    }

    /**
     * One picture, which a template, an archived winner and a single plot are.
     *
     * <p>A set of several is refused rather than cut down to its first piece. Read as one, a merged build's
     * picture would put back one square and leave the rest as they are while saying it was restored.
     */
    static BlockSnapshot read(DataInputStream data) throws IOException {
        List<BlockSnapshot> pieces = readSet(data);
        if (pieces.size() != 1) {
            throw new IOException(
                    "this picture is a merged build in " + pieces.size() + " pieces, and one was asked for");
        }
        return pieces.get(0);
    }

    /** Every piece a file holds, one for a file of the first format. */
    static List<BlockSnapshot> readSet(DataInputStream data) throws IOException {
        int format = data.readInt();
        if (format != FORMAT && format != SET) {
            throw new IOException("this snapshot was written in format " + format + " and this release reads " + FORMAT
                    + " and " + SET);
        }
        data.readUTF();
        data.readInt();
        data.readInt();
        data.readLong();
        int count = format == FORMAT ? 1 : data.readInt();
        if (count < 1) {
            throw new IOException("this snapshot says it holds " + count + " pieces");
        }
        List<BlockSnapshot> pieces = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            pieces.add(piece(data));
        }
        return List.copyOf(pieces);
    }

    private static void header(DataOutputStream data, PlotId plot, Instant takenAt) throws IOException {
        data.writeUTF(plot.world());
        data.writeInt(plot.x());
        data.writeInt(plot.z());
        data.writeLong(takenAt.toEpochMilli());
    }

    private static void piece(DataOutputStream data, BlockSnapshot snapshot) throws IOException {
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

    private static BlockSnapshot piece(DataInputStream data) throws IOException {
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
