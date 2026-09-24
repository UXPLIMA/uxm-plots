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

/**
 * Which shipped examples have been written out, so each is written once and a deleted one stays deleted.
 *
 * <p>A world, a contest and a catalogue ship as examples, and every start wrote back whichever was missing. So an
 * operator who deleted the example contest had it again on the next start, a server in a network that holds no plot
 * world was handed one, and a catalogue deleted to offer nothing, which its own header says is a perfectly good
 * answer, was offered again.
 *
 * <p>The record is a list of paths in {@value #LEDGER}. A file on disk is added to it as it is seen; a file missing
 * from disk and missing from the list is written and added. On a server that ran before the list existed, the files
 * it has are listed on the first start and one it lacks is written that once, which is also how a file a later
 * release adds reaches a server that has run for a year.
 */
final class WrittenOnce {

    /** The list, in the plugin's folder. */
    static final String LEDGER = ".written";

    private final Path folder;
    private final Set<String> written;

    WrittenOnce(Path folder) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.written = read(folder.resolve(LEDGER));
    }

    /** Whether {@code resource} should be written now, noting it as written either way. */
    boolean shouldWrite(String resource) {
        Objects.requireNonNull(resource, "resource");
        if (Files.isRegularFile(folder.resolve(resource))) {
            written.add(resource);
            return false;
        }
        return written.add(resource);
    }

    /** Keep the list for the next start. */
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
