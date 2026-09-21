package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every listener this plugin writes is handed to the server.
 *
 * <p>A listener nobody registers compiles, passes every test that does not need a server, and does nothing
 * at all. There is no error, no warning and no line in a log: the events simply never reach it, and what an
 * operator sees is a protection that is not there.
 *
 * <p>This guard exists because it happened here. The cross boundary listener was registered, and a later
 * edit to the composition root replaced the block it sat in and took it with it. Every test stayed green,
 * because nothing else in this plugin knows that class is meant to be running.
 *
 * <p>The check is the two halves: a class under {@code listener/} that implements {@code Listener}, and its
 * name inside a {@code registerEvents} call in the composition root.
 */
final class EveryListenerIsRegisteredTest {

    private static final Path SOURCE = Path.of("src", "main", "java");

    private static final Path LISTENERS =
            SOURCE.resolve(Path.of("com", "uxplima", "plots", "adapter", "inbound", "listener"));

    private static final Path ROOT =
            SOURCE.resolve(Path.of("com", "uxplima", "plots", "bootstrap", "PluginModule.java"));

    @Test
    @DisplayName("every listener this plugin writes is registered by the composition root")
    void everyListenerIsRegistered() throws IOException {
        String root = Files.readString(ROOT, StandardCharsets.UTF_8);
        List<String> unregistered = new ArrayList<>();

        for (String listener : listeners()) {
            if (!root.contains("new " + listener + "(")) {
                unregistered.add(listener);
            }
        }

        assertThat(unregistered)
                .describedAs("a listener nobody registers compiles, says nothing and does nothing: the events"
                        + " never reach it and what an operator sees is a protection that is not there")
                .isEmpty();
    }

    @Test
    @DisplayName("there are listeners, so the check above cannot pass by finding none")
    void thereAreListeners() throws IOException {
        assertThat(listeners()).isNotEmpty();
    }

    /** Every class under the listener package that really is one. */
    private static List<String> listeners() throws IOException {
        if (!Files.isDirectory(LISTENERS)) {
            return List.of();
        }
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.list(LISTENERS)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                String name = file.getFileName().toString();
                if (name.equals("package-info.java")) {
                    continue;
                }
                if (Files.readString(file, StandardCharsets.UTF_8).contains("implements Listener")) {
                    found.add(name.substring(0, name.length() - ".java".length()));
                }
            }
        }
        return found;
    }
}
