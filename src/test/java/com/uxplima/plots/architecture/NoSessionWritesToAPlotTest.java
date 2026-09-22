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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A shared building session never writes to a plot.
 *
 * <p>This is the feature, not a tidiness rule. Every member list in this market is full of people who were
 * trusted once for an afternoon, and no owner has any idea who they are now. A session exists so that
 * inviting somebody for an hour leaves nothing behind: the rights end with the clock and there is no list
 * to tidy.
 *
 * <p>One line would undo it. {@code plots.save(plot.withMember(guest, Set.of(BUILD)))} inside the join is
 * the obvious way to make a guest able to build, it works, every test of the session still passes, and the
 * guest is a member of that plot for ever. The behaviour test beside this one catches it for the paths it
 * walks; this catches it for the ones nobody wrote a test for yet, which is where it would actually be
 * added.
 *
 * <p>The two writing verbs are named rather than every method of the repository, because a session reads
 * the plot for a living: it has to know who owns it and who is already trusted. Reading is the whole of
 * what it may do.
 *
 * <p>Requirement forty six: the shared building session, which lends the build and never the plot.
 */
final class NoSessionWritesToAPlotTest {

    private static final Path SESSIONS =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "application", "BuildSessions.java");

    /** The two calls that change a plot, however the field holding the repository is named. */
    private static final Pattern WRITES = Pattern.compile("\\.(save|delete)\\s*\\(");

    /** A plot being rebuilt with something different about it, which is the step before a write. */
    private static final Pattern CHANGES =
            Pattern.compile("\\.(withMember|withBan|withoutBan|withListing|withFlag|ownedBy|renamedTo)\\s*\\(");

    @Test
    @DisplayName("a session never saves or deletes a plot")
    void nosessionWritesAPlot() throws IOException {
        assertThat(found(WRITES))
                .describedAs("A session that wrote to the plot would leave the guest behind for ever, which"
                        + " is the one thing the feature exists to avoid. Read the plot, never write it.")
                .isEmpty();
    }

    @Test
    @DisplayName("a session never even builds a changed plot, because the only use for one is writing it")
    void nosessionChangesAPlot() throws IOException {
        assertThat(found(CHANGES))
                .describedAs("A plot rebuilt with a member added is one line from being saved, and the line"
                        + " that saves it is the one somebody adds in a hurry.")
                .isEmpty();
    }

    @Test
    @DisplayName("the session code was really read, so a clean pass is not an empty file")
    void thesessionCodeWasRead() throws IOException {
        String source = Files.readString(SESSIONS, StandardCharsets.UTF_8);

        assertThat(source)
                .describedAs("a session reads the plot for a living, so a file that never mentions the"
                        + " repository is not the file this guard was written for")
                .contains("plots.find(");
    }

    private static List<String> found(Pattern pattern) throws IOException {
        String source = Files.readString(SESSIONS, StandardCharsets.UTF_8);
        List<String> hits = new ArrayList<>();
        Matcher found = pattern.matcher(source);
        while (found.find()) {
            hits.add(found.group(1));
        }
        return hits;
    }
}
