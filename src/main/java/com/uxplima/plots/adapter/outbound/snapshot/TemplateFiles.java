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

@NullMarked
public final class TemplateFiles {

    private static final String SUFFIX = ".snapshot";

    private static final java.util.regex.Pattern A_NAME = java.util.regex.Pattern.compile("[a-z0-9][a-z0-9_-]{0,31}");

    private final Path folder;

    public TemplateFiles(Path folder) {
        this.folder = Objects.requireNonNull(folder, "folder");
    }

    public static boolean isAName(String name) {
        Objects.requireNonNull(name, "name");
        return A_NAME.matcher(name.trim().toLowerCase(Locale.ROOT)).matches();
    }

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

    public int count() {
        return all().size();
    }

    private Path fileFor(String name) {
        return folder.resolve(name.trim().toLowerCase(Locale.ROOT) + SUFFIX);
    }
}
