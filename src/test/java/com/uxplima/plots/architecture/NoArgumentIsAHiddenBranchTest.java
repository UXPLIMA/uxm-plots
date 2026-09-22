package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * No command handler reads a word out of an argument and treats it as a verb.
 *
 * <p>{@code /plot sell cancel}, {@code /plot rent cancel}, {@code /plot slots buy}, {@code /plot feel <kind>
 * list}, {@code /plot mute <player> off}, {@code /plot template save} and {@code /plot renting mine} were each a
 * word a handler compared an argument against. Every one of them was a verb commands.conf could not see: an
 * operator could not rename it, alias it or turn it off, and a server in another language typed the English
 * word. One of them read a node by hand and sent a refusal of its own. Each is a branch of its own now.
 */
final class NoArgumentIsAHiddenBranchTest {

    private static final Path COMMANDS =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "command");

    /** A literal word compared against something, either way round. */
    private static final Pattern WORD =
            Pattern.compile("\"[a-z-]+\"\\.equals(?:IgnoreCase)?\\(|\\.equals(?:IgnoreCase)?\\(\"[a-z-]+\"\\)");

    /** A handler reading a node for itself, which the library does for every branch that names one. */
    private static final Pattern NODE = Pattern.compile("\\.hasPermission\\(\"");

    @Test
    @DisplayName("no command handler compares an argument against a word, or reads a node by hand")
    void noHiddenBranch() throws IOException {
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.list(COMMANDS)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file, StandardCharsets.UTF_8)
                        .replaceAll("(?s)/\\*.*?\\*/", "")
                        .replaceAll("//[^\\n]*", "");
                for (Pattern pattern : List.of(WORD, NODE)) {
                    Matcher hit = pattern.matcher(code);
                    while (hit.find()) {
                        found.add(file.getFileName() + ": " + hit.group());
                    }
                }
            }
        }

        assertThat(found)
                .describedAs("a word a handler reads out of an argument is a verb commands.conf cannot rename,"
                        + " alias or turn off. Make it a branch, and let the library ask its node.")
                .isEmpty();
    }
}
