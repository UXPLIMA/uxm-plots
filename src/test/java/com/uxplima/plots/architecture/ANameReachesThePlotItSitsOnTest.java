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
 * A plot's name is a thing you can type at it, not only a thing written above it.
 *
 * <p>Requirement seven: the grid id is the identity, a name sits on top of it, and <b>every command takes
 * either</b>. Names were stored, drawn on the hologram, shown in the gallery and printed in the panel, and
 * nothing in the plugin could be addressed by one. A player who named their build told a friend a word
 * that every command answered with "that is not a plot".
 *
 * <p>The other half of the requirement held from the start and is the half that would have been expensive:
 * a snapshot, an archive entry, a contest record and a vote all store the id, so a rename orphans nothing.
 * Only the plot's own row holds the name. That is why this could be fixed by adding a reader rather than
 * by moving data.
 *
 * <p><b>A name is not unique and the brief does not ask it to be.</b> Two people naming their builds
 * "Cathedral" is not a mistake either of them made. So the id is tried first, because it cannot be
 * ambiguous, and several matches are said out loud with their ids rather than settled by a rule nobody
 * wrote down. The nearest, the newest, the highest rated: each is defensible, none is in the brief, and
 * that is exactly when a plugin asks instead of choosing.
 *
 * <p>One resolver rather than one per command. Two commands answering the same question differently is how
 * a name works in one place and not the other, and the player who finds that cannot tell which of the two
 * is the bug.
 */
final class ANameReachesThePlotItSitsOnTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path RESOLVER = MAIN.resolve(Path.of("adapter", "inbound", "PlotsByName.java"));

    private static final Path COMMANDS = MAIN.resolve(Path.of("adapter", "inbound", "command"));

    /**
     * A command taking a written plot, which is the shape this requirement is about: one word, or the rest of the
     * line, which is how an id with a colon and a semicolon fits.
     */
    private static final Pattern TAKES_A_PLOT =
            Pattern.compile("@Arg\\((?:\"plot\"|value = \"plot\"[^)]*)\\) String (\\w+)");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces. */
    private static String bodyOf(String code, int from) {
        int open = code.indexOf('{', from);
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("a body beginning at " + from + " is never closed");
    }

    @Test
    @DisplayName("every command that takes a written plot takes a name as well as an id")
    void everycommandTakesEither() throws IOException {
        List<String> idOnly = new ArrayList<>();

        try (Stream<Path> walking = Files.walk(COMMANDS)) {
            for (Path file : walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                String code = codeOf(file);
                Matcher takes = TAKES_A_PLOT.matcher(code);
                while (takes.find()) {
                    // Whitespace flattened first. The formatter puts the call across three lines, and a
                    // check that read it as typed failed on the very command this guard was written for.
                    String body = bodyOf(code, takes.end()).replaceAll("\\s+", "");
                    if (!body.contains("byName.of(") && !body.contains("byName().of(")) {
                        idOnly.add(file.getFileName() + " takes a written plot and reads only the id");
                    }
                }
            }
        }

        assertThat(idOnly)
                .describedAs("a player who named their build told a friend a word that every command"
                        + " answered with 'that is not a plot'")
                .isEmpty();
    }

    @Test
    @DisplayName("the id is tried before the name, because an id cannot be ambiguous")
    void theidGoesFirst() throws IOException {
        String resolving = bodyOf(
                        codeOf(RESOLVER),
                        codeOf(RESOLVER)
                                .indexOf("public Optional<PlotId> of(Player who, String written, Keys unknown)"))
                .replaceAll("\\s+", "");

        assertThat(resolving.indexOf("PlotId.parse(written)"))
                .describedAs("a name that shadowed an id would make a plot unreachable by the one thing"
                        + " about it that cannot be taken")
                .isNotNegative()
                .isLessThan(resolving.indexOf("plots.named(written)"));
    }

    @Test
    @DisplayName("several plots with one name are said out loud rather than chosen between")
    void severalAreSaid() throws IOException {
        String resolving = bodyOf(
                        codeOf(RESOLVER),
                        codeOf(RESOLVER)
                                .indexOf("public Optional<PlotId> of(Player who, String written, Keys unknown)"))
                .replaceAll("\\s+", "");

        // The nearest, the newest, the highest rated: each is defensible and none is in the brief. A
        // plugin that picked one would be answering a question nobody asked it, and the player would not
        // know it had.
        assertThat(resolving)
                .describedAs("a name is not unique and the brief does not ask it to be, so the ids are"
                        + " named and the player says which")
                .contains("named.size()>1")
                .contains("Keys.PLOT_SEVERAL_NAMED");
    }

    @Test
    @DisplayName("the records that outlive a rename still store the id")
    void arenameOrphansNothing() throws IOException {
        List<String> byName = new ArrayList<>();

        for (String store : List.of(
                "SqlContestVoteRepository.java",
                "SqlContestResultRepository.java",
                "SqlArchiveRepository.java",
                "SqlSnapshotRepository.java")) {
            try (Stream<Path> walking = Files.walk(MAIN)) {
                for (Path file : walking.filter(
                                path -> path.getFileName().toString().equals(store))
                        .toList()) {
                    if (codeOf(file).contains("PlotName")) {
                        byName.add(store + " stores a name, so a rename orphans its rows");
                    }
                }
            }
        }

        // The expensive half of the requirement, which held from the start. Only the plot's own row keeps
        // the name, which is why this was a reader to add rather than data to move.
        assertThat(byName)
                .describedAs("a snapshot, an archive entry, a contest record and a vote always store the"
                        + " id, so a rename never orphans a row")
                .isEmpty();
    }

    @Test
    @DisplayName("the sweep above finds the commands it says it reads")
    void thesweepFindsTheCommands() throws IOException {
        int found = 0;
        try (Stream<Path> walking = Files.walk(COMMANDS)) {
            for (Path file :
                    walking.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher takes = TAKES_A_PLOT.matcher(codeOf(file));
                while (takes.find()) {
                    found++;
                }
            }
        }

        assertThat(found)
                .describedAs("this plugin has a command that goes to a plot and one that decides a report"
                        + " about one, so a sweep that finds none has stopped reading")
                .isGreaterThan(1);
    }
}
