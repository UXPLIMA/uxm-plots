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
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import org.jspecify.annotations.NullMarked;

/**
 * The layouts an operator keeps to hand out: {@code templates/<name>.snapshot}.
 *
 * <p>A template is a plot's worth of blocks with a name instead of a plot. That is the whole difference
 * from a snapshot, and it is the difference that matters: a snapshot belongs to the plot it was taken from
 * and dies with it, a template belongs to the server and is put down wherever somebody asks.
 *
 * <p>The same on-disk format, through the same writer, so a template written today is readable by the same
 * code that reads a snapshot and neither can drift from the other.
 *
 * <p>A name is a file name, so it is checked rather than trusted. An operator who types a name with a
 * slash in it is typing a path, and a plugin that wrote where it was told would be a plugin that writes
 * anywhere on the disk.
 */
@NullMarked
public final class TemplateFiles {

    /** What a template file is called, which is the same suffix a snapshot uses because it is one. */
    private static final String SUFFIX = ".snapshot";

    /** What a name may be made of. Anything else is a path or a surprise. */
    private static final java.util.regex.Pattern A_NAME = java.util.regex.Pattern.compile("[a-z0-9][a-z0-9_-]{0,31}");

    private final Path folder;

    public TemplateFiles(Path folder) {
        this.folder = Objects.requireNonNull(folder, "folder");
    }

    /** Whether somebody's name is one this will write to a file. */
    public static boolean isAName(String name) {
        Objects.requireNonNull(name, "name");
        return A_NAME.matcher(name.trim().toLowerCase(Locale.ROOT)).matches();
    }

    /** Every template the operator keeps, in the order a folder listing gives them. */
    public List<String> all() {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        List<String> found = new ArrayList<>();
        try (java.util.stream.Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(path -> path.toString().endsWith(SUFFIX))
                    .sorted()
                    .toList()) {
                String name = file.getFileName().toString();
                found.add(name.substring(0, name.length() - SUFFIX.length()));
            }
        } catch (IOException unreadable) {
            return List.of();
        }
        return List.copyOf(found);
    }

    /**
     * Keep one under a name.
     *
     * <p>Overwrites whatever was there. A template is a thing an operator maintains, and asking them to
     * delete one before saving over it is asking them to do two steps for one intention.
     */
    public void save(String name, PlotId from, BlockSnapshot layout, Instant when) throws IOException {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(layout, "layout");
        Objects.requireNonNull(when, "when");
        if (!isAName(name)) {
            throw new IOException(name + " is not a template name: letters, numbers, hyphens and underscores");
        }
        Files.createDirectories(folder);
        Path file = fileFor(name);
        try (OutputStream out = new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(file)));
                DataOutputStream data = new DataOutputStream(out)) {
            SnapshotFormat.write(data, from, layout, when);
        }
    }

    /** Read one back, or empty when the operator keeps no such template. */
    public Optional<BlockSnapshot> read(String name) throws IOException {
        Objects.requireNonNull(name, "name");
        if (!isAName(name)) {
            return Optional.empty();
        }
        Path file = fileFor(name);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try (InputStream in = new GZIPInputStream(new BufferedInputStream(Files.newInputStream(file)));
                DataInputStream data = new DataInputStream(in)) {
            return Optional.of(SnapshotFormat.read(data));
        }
    }

    /** How many templates are kept, which the doctor reports. */
    public int count() {
        return all().size();
    }

    private Path fileFor(String name) {
        return folder.resolve(name.trim().toLowerCase(Locale.ROOT) + SUFFIX);
    }
}
