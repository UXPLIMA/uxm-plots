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

@NullMarked
final class SnapshotFormat {

    private static final int FORMAT = 1;

    private static final int SET = 2;

    private static final int CHUNKED = 3;

    private static final int FIRST = 4096;

    private SnapshotFormat() {}

    static void write(DataOutputStream data, PlotId plot, BlockSnapshot snapshot, Instant takenAt) throws IOException {
        writeSet(data, plot, List.of(snapshot), takenAt);
    }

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

    static BlockSnapshot read(DataInputStream data) throws IOException {
        List<BlockSnapshot> pieces = readSet(data);
        if (pieces.size() != 1) {
            throw new IOException(
                    "this picture is a merged build in " + pieces.size() + " pieces, and one was asked for");
        }
        return pieces.get(0);
    }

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

    private static int counted(int claimed, String what) throws IOException {
        if (claimed < 0) {
            throw new IOException("this snapshot says it holds " + claimed + " " + what);
        }
        return claimed;
    }
}
