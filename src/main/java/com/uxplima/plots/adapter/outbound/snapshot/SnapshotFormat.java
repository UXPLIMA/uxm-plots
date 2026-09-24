package com.uxplima.plots.adapter.outbound.snapshot;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.work.BlockWalk;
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

    /**
     * The first format, one piece in one list, which is still read. Every format's number is written first, so a file
     * from a later release is refused rather than misread.
     */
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

    /**
     * The format written now: a set, each piece cut into one section per chunk, each section checked.
     *
     * <p>Requirement twenty five asks for a file split at chunk boundaries. The runs were already cut where the world
     * is and restored a chunk at a time, but the file was one list, so a chunk could not be found, checked or put back
     * without reading every run before it, and one damaged byte anywhere cost the whole picture without saying where.
     * A section carries its chunk, its runs and a checksum over them, and the reader holds each to all three.
     */
    private static final int CHUNKED = 3;

    /**
     * How many entries a list starts with room for, whatever the file claims.
     *
     * <p>A count in a file is a claim, and a damaged file claims anything. Sized to the claim, a file that
     * said two billion runs asked for sixteen gigabytes before reading one, and the answer was the server
     * running out of memory rather than a picture that would not open. The lists grow as entries are really
     * read, so a false count ends at the end of the file instead.
     */
    private static final int FIRST = 4096;

    private SnapshotFormat() {}

    static void write(DataOutputStream data, PlotId plot, BlockSnapshot snapshot, Instant takenAt) throws IOException {
        writeSet(data, plot, List.of(snapshot), takenAt);
    }

    /** Several pieces under one header, which is a picture of a merged build. */
    static void writeSet(DataOutputStream data, PlotId plot, List<BlockSnapshot> pieces, Instant takenAt)
            throws IOException {
        if (pieces.isEmpty()) {
            throw new IllegalArgumentException("a set of no pieces is a picture of nothing");
        }
        data.writeInt(CHUNKED);
        header(data, plot, takenAt);
        data.writeInt(pieces.size());
        for (BlockSnapshot snapshot : pieces) {
            chunkedPiece(data, snapshot);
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
        if (format != FORMAT && format != SET && format != CHUNKED) {
            throw new IOException("this snapshot was written in format " + format + " and this release reads " + FORMAT
                    + ", " + SET + " and " + CHUNKED);
        }
        data.readUTF();
        data.readInt();
        data.readInt();
        data.readLong();
        int count = format == FORMAT ? 1 : data.readInt();
        if (count < 1) {
            throw new IOException("this snapshot says it holds " + count + " pieces");
        }
        List<BlockSnapshot> pieces = new ArrayList<>(Math.min(count, FIRST));
        for (int index = 0; index < count; index++) {
            pieces.add(format == CHUNKED ? chunkedPiece(data) : piece(data));
        }
        return List.copyOf(pieces);
    }

    private static void header(DataOutputStream data, PlotId plot, Instant takenAt) throws IOException {
        data.writeUTF(plot.world());
        data.writeInt(plot.x());
        data.writeInt(plot.z());
        data.writeLong(takenAt.toEpochMilli());
    }

    /**
     * One piece in sections: its area, its heights and its palette, then for each chunk in the order the walk visits
     * them, the chunk, its runs and a checksum over them.
     *
     * <p>A run that reaches across a chunk line, which a picture from before the runs were cut at chunk lines can hold,
     * is cut in two here, so every section holds its own chunk's blocks and nothing else.
     */
    private static void chunkedPiece(DataOutputStream data, BlockSnapshot snapshot) throws IOException {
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
        List<BlockWalk.ChunkPart> parts = BlockWalk.chunks(bounds, snapshot.lowestY(), snapshot.highestY());
        data.writeInt(parts.size());
        int[] materials = snapshot.runMaterials();
        int[] lengths = snapshot.runLengths();
        int run = 0;
        long leftInRun = lengths.length == 0 ? 0 : lengths[0];
        for (BlockWalk.ChunkPart part : parts) {
            List<int[]> section = new ArrayList<>();
            long needed = part.blocks();
            while (needed > 0) {
                int taken = (int) Math.min(needed, leftInRun);
                section.add(new int[] {materials[run], taken});
                needed -= taken;
                leftInRun -= taken;
                if (leftInRun == 0 && run + 1 < lengths.length) {
                    run++;
                    leftInRun = lengths[run];
                }
            }
            data.writeInt(part.chunkX());
            data.writeInt(part.chunkZ());
            data.writeInt(section.size());
            data.writeLong(checksum(section));
            for (int[] one : section) {
                data.writeInt(one[0]);
                data.writeInt(one[1]);
            }
        }
    }

    /**
     * One piece in sections, each held to the chunk the walk expects next, to that chunk's number of blocks and to its
     * checksum. A section that fails one is named, so a damaged picture says which chunk it lost.
     */
    private static BlockSnapshot chunkedPiece(DataInputStream data) throws IOException {
        try {
            PlotBounds bounds = new PlotBounds(data.readInt(), data.readInt(), data.readInt(), data.readInt());
            int lowestY = data.readInt();
            int highestY = data.readInt();
            int paletteSize = counted(data.readInt(), "palette entries");
            List<String> palette = new ArrayList<>(Math.min(paletteSize, FIRST));
            for (int index = 0; index < paletteSize; index++) {
                palette.add(data.readUTF());
            }
            List<BlockWalk.ChunkPart> parts = BlockWalk.chunks(bounds, lowestY, highestY);
            int sections = data.readInt();
            if (sections != parts.size()) {
                throw new IOException(
                        "this snapshot holds " + sections + " chunk sections where its area has " + parts.size());
            }
            List<int[]> runs = new ArrayList<>();
            for (BlockWalk.ChunkPart part : parts) {
                runs.addAll(section(data, part));
            }
            int[] materials = new int[runs.size()];
            int[] lengths = new int[runs.size()];
            for (int index = 0; index < runs.size(); index++) {
                materials[index] = runs.get(index)[0];
                lengths[index] = runs.get(index)[1];
            }
            return new BlockSnapshot(bounds, lowestY, highestY, palette, materials, lengths);
        } catch (IllegalArgumentException damaged) {
            throw new IOException("this snapshot is damaged: " + damaged.getMessage(), damaged);
        }
    }

    /** One chunk's section, read and held to its place, its size and its checksum. */
    private static List<int[]> section(DataInputStream data, BlockWalk.ChunkPart part) throws IOException {
        int chunkX = data.readInt();
        int chunkZ = data.readInt();
        if (chunkX != part.chunkX() || chunkZ != part.chunkZ()) {
            throw new IOException("this snapshot has chunk " + chunkX + "," + chunkZ + " where chunk " + part.chunkX()
                    + "," + part.chunkZ() + " belongs");
        }
        int count = counted(data.readInt(), "runs in chunk " + chunkX + "," + chunkZ);
        long written = data.readLong();
        List<int[]> section = new ArrayList<>(Math.min(count, FIRST));
        long blocks = 0;
        for (int index = 0; index < count; index++) {
            int[] run = {data.readInt(), data.readInt()};
            blocks += run[1];
            section.add(run);
        }
        if (blocks != part.blocks() || checksum(section) != written) {
            throw new IOException("this snapshot is damaged in chunk " + chunkX + "," + chunkZ);
        }
        return section;
    }

    /** A checksum over a section's runs, as they are written. */
    private static long checksum(List<int[]> section) {
        CRC32 crc = new CRC32();
        java.nio.ByteBuffer buffer = java.nio.ByteBuffer.allocate(8);
        for (int[] run : section) {
            buffer.clear();
            buffer.putInt(run[0]).putInt(run[1]);
            crc.update(buffer.array(), 0, 8);
        }
        return crc.getValue();
    }

    /**
     * One piece, or an {@link IOException} when the file is damaged in any way at all.
     *
     * <p>Every way a piece can be wrong is said as the one kind of failure a reader catches. The bounds and the
     * runs refuse a wrong shape with an {@link IllegalArgumentException}, and that used to pass straight
     * through a catch of an unreadable file: a restore of a damaged picture stopped on its lane and told the
     * owner nothing.
     */
    private static BlockSnapshot piece(DataInputStream data) throws IOException {
        try {
            PlotBounds bounds = new PlotBounds(data.readInt(), data.readInt(), data.readInt(), data.readInt());
            int lowestY = data.readInt();
            int highestY = data.readInt();
            int paletteSize = counted(data.readInt(), "palette entries");
            List<String> palette = new ArrayList<>(Math.min(paletteSize, FIRST));
            for (int index = 0; index < paletteSize; index++) {
                palette.add(data.readUTF());
            }
            int runs = counted(data.readInt(), "runs");
            int[] materials = new int[Math.min(runs, FIRST)];
            int[] lengths = new int[materials.length];
            for (int index = 0; index < runs; index++) {
                if (index == materials.length) {
                    materials = java.util.Arrays.copyOf(materials, Math.min(runs, materials.length * 2));
                    lengths = java.util.Arrays.copyOf(lengths, materials.length);
                }
                materials[index] = data.readInt();
                lengths[index] = data.readInt();
            }
            return new BlockSnapshot(bounds, lowestY, highestY, palette, materials, lengths);
        } catch (IllegalArgumentException damaged) {
            throw new IOException("this snapshot is damaged: " + damaged.getMessage(), damaged);
        }
    }

    /** A count out of the file, refused when it cannot be one. */
    private static int counted(int claimed, String what) throws IOException {
        if (claimed < 0) {
            throw new IOException("this snapshot says it holds " + claimed + " " + what);
        }
        return claimed;
    }
}
