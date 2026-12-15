package com.uxplima.plots.bootstrap;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

final class WrittenOnce {

    static final String LEDGER = ".written";

    private final Path folder;
    private final Set<String> written;

    WrittenOnce(Path folder) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.written = read(folder.resolve(LEDGER));
    }

    boolean shouldWrite(String resource) {
        Objects.requireNonNull(resource, "resource");
        if (Files.isRegularFile(folder.resolve(resource))) {
            written.add(resource);
            return false;
        }
        return written.add(resource);
    }

    void save() {
        try {
            Files.createDirectories(folder);
            Files.write(folder.resolve(LEDGER), List.copyOf(written), StandardCharsets.UTF_8);
        } catch (IOException unwritable) {
            throw new UncheckedIOException(unwritable);
        }
    }

    private static Set<String> read(Path ledger) {
        Set<String> read = new TreeSet<>();
        if (!Files.isRegularFile(ledger)) {
            return read;
        }
        try {
            for (String line : Files.readAllLines(ledger, StandardCharsets.UTF_8)) {
                if (!line.isBlank()) {
                    read.add(line.strip());
                }
            }
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        return read;
    }
}
