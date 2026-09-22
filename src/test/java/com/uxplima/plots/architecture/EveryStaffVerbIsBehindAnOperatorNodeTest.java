package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every verb on the staff bench is behind a node that nobody holds by default.
 *
 * <p>The bench resets any plot, sets any owner, deletes, decides reports and reads the inactive list. One
 * of those verbs shipped with {@code default: true} is every player on the server able to reset anybody's
 * build, and nothing at runtime says so: it works perfectly, for everybody, until the morning somebody
 * finds it.
 *
 * <p>Three things are held, because the mistake has three shapes and they are all one line.
 *
 * <p>A bench verb with no {@code @Permission} at all is the first. uxmLib falls back to the command's own
 * node, which is the root's, and the root is something players are meant to be able to type.
 *
 * <p>A bench verb behind a node outside {@code uxmplots.admin.} is the second. It may well be declared as
 * {@code op}, but an operator granting their staff group {@code uxmplots.admin.*} would not grant it, and
 * they would never know which of the bench their staff cannot reach.
 *
 * <p>And a node declared with any default but {@code op} is the third, which is the one that actually
 * hands the bench to the server.
 */
final class EveryStaffVerbIsBehindAnOperatorNodeTest {

    private static final Path BENCH = Path.of(
            "src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "command", "AdminCommand.java");

    private static final Path DESCRIPTOR = Path.of("src", "main", "resources", "paper-plugin.yml");

    /** What the bench is meant to be behind. */
    private static final String PREFIX = "uxmplots.admin.";

    /**
     * A branch and whatever sits above it, so a missing permission is visible as a gap.
     *
     * <p>Both spellings. A branch an operator can rename is written {@code @FromConfig(value = "...")}
     * and the library rewrites it into the {@code @Subcommand} the DSL expects, so the annotation this
     * scan used to look for is produced at registration and is not in the file. A pattern that knew only
     * the bare form read no staff verb at all the day they became configurable, and said so by passing.
     */
    private static final Pattern VERB = Pattern.compile(
            "(?s)@(?:Subcommand\\(|FromConfig\\(value\\s*=\\s*)\"([^\"]*)\"[^)]*\\)(.{0,200}?)public\\s+void\\s+(\\w+)\\s*\\(");

    /** The node a verb names. */
    private static final Pattern PERMISSION = Pattern.compile("@Permission\\(\"([a-z0-9.]+)\"\\)");

    @Test
    @DisplayName("every verb on the bench names a node under the admin prefix")
    void everybenchVerbNamesAnAdminNode() throws IOException {
        List<String> loose = new ArrayList<>();
        String source = Files.readString(BENCH, StandardCharsets.UTF_8);

        Matcher verbs = VERB.matcher(source);
        while (verbs.find()) {
            Matcher node = PERMISSION.matcher(verbs.group(2));
            if (!node.find()) {
                loose.add(verbs.group(3) + " names no node at all");
                continue;
            }
            if (!node.group(1).startsWith(PREFIX)) {
                loose.add(verbs.group(3) + " is behind " + node.group(1));
            }
        }

        assertThat(loose)
                .describedAs(
                        "A bench verb with no node falls back to the root's, which players are meant to"
                                + " be able to type. One outside %s is one an operator granting %s* to their staff"
                                + " would silently not grant.",
                        PREFIX, PREFIX)
                .isEmpty();
    }

    @Test
    @DisplayName("every admin node is declared with a default of op")
    void everyadminNodeDefaultsToOp() throws IOException {
        List<String> open = new ArrayList<>();
        List<String> lines = Files.readAllLines(DESCRIPTOR, StandardCharsets.UTF_8);

        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index).strip();
            if (!line.startsWith(PREFIX) || !line.endsWith(":")) {
                continue;
            }
            String node = line.substring(0, line.length() - 1);
            String fallback = defaultOf(lines, index);
            if (!"op".equals(fallback)) {
                open.add(node + " defaults to " + fallback);
            }
        }

        assertThat(open)
                .describedAs("A bench node that does not default to op is the bench handed to the whole"
                        + " server. It works perfectly, for everybody, until the morning somebody finds it.")
                .isEmpty();
    }

    @Test
    @DisplayName("both sides were really read, so a clean pass is not two empty scans")
    void bothsidesWereRead() throws IOException {
        assertThat(verbsOnTheBench())
                .describedAs("the bench has verbs, so a scan that finds none is broken")
                .hasSizeGreaterThan(3);
        assertThat(Files.readString(DESCRIPTOR, StandardCharsets.UTF_8))
                .describedAs("the descriptor declares admin nodes, so one without any is not the file this"
                        + " guard was written for")
                .contains(PREFIX);
    }

    private static Set<String> verbsOnTheBench() throws IOException {
        Set<String> found = new LinkedHashSet<>();
        Matcher verbs = VERB.matcher(Files.readString(BENCH, StandardCharsets.UTF_8));
        while (verbs.find()) {
            found.add(verbs.group(3));
        }
        return found;
    }

    /** The default written under a node, or what is missing when nothing is. */
    private static String defaultOf(List<String> lines, int at) {
        for (int index = at + 1; index < Math.min(lines.size(), at + 4); index++) {
            String line = lines.get(index).strip();
            if (line.startsWith("default:")) {
                return line.substring("default:".length()).strip();
            }
            if (line.endsWith(":") && !line.startsWith("description")) {
                break;
            }
        }
        return "nothing";
    }
}
