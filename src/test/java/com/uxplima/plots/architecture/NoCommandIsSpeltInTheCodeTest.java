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
 * Fails when the code spells a command a player is told to type.
 *
 * <p>Every command can be renamed in commands.conf, and a line that says "type /plot reset to confirm" is wrong the
 * day an operator renames it: the player types what they were told and the server does not know it. Five
 * confirmations, a session invitation and the guestbook's hint all spelt {@code /plot} and a branch this way. A
 * line that names a command asks {@code PlotReplies.commandLine}, which reads the file.
 *
 * <p>The source is read rather than the bytecode, for the reason {@link NoInlineTextTest} gives: a literal is not a
 * dependency, so ArchUnit cannot see one.
 */
final class NoCommandIsSpeltInTheCodeTest {

    private static final Path SOURCE_ROOT = Path.of("src", "main", "java");

    /** A literal that opens with a slash and a letter, which is how a command is written and nothing else is. */
    private static final Pattern COMMAND_LITERAL = Pattern.compile("\"/[a-z][^\"]*\"");

    @Test
    @DisplayName("no source file spells a command a player is told to type")
    void noCommandIsSpelt() throws IOException {
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(SOURCE_ROOT)) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                offenders.addAll(commandsIn(file));
            }
        }

        assertThat(offenders)
                .describedAs("Ask PlotReplies.commandLine for the branch, so the line follows commands.conf.")
                .isEmpty();
    }

    @Test
    @DisplayName("the scan sees a spelt command, so a clean pass means there are none rather than none seen")
    void theScanCanSeeOne() throws IOException {
        Path sample = Files.createTempFile("spelt", ".java");
        try {
            Files.writeString(sample, "send(player, Keys.ASK, Text.placeholder(\"command\", \"/plot reset\"));\n");
            assertThat(commandsIn(sample)).hasSize(1);
        } finally {
            Files.delete(sample);
        }
    }

    private static List<String> commandsIn(Path file) throws IOException {
        List<String> found = new ArrayList<>();
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index).strip();
            // A comment may show a command while it explains one. Only code counts.
            if (line.startsWith("*") || line.startsWith("//") || line.startsWith("/*")) {
                continue;
            }
            Matcher matcher = COMMAND_LITERAL.matcher(line);
            if (matcher.find()) {
                found.add(file.getFileName() + ":" + (index + 1) + " -> " + matcher.group());
            }
        }
        return found;
    }
}
