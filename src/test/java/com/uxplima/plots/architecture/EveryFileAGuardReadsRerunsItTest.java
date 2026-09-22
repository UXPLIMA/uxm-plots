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
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every file a guard reads is one whose change runs the guards again.
 *
 * <p>Gradle reruns the tests when their inputs change, and it knows their inputs as the compiled classes and
 * the processed resources. A guard that reads a document, the brief, the catalogue or the source as text
 * reads something Gradle was never told about, so a change to that alone left the test task up to date and
 * the build green without the guard running. It was found when a break of a document guard printed nothing.
 *
 * <p>So the test task declares what the guards read, and this holds the two lists together: every place a
 * guard opens by path is either compiled into the tests, processed onto their classpath, or declared.
 */
final class EveryFileAGuardReadsRerunsItTest {

    private static final Path GUARDS = Path.of("src", "test", "java");
    private static final Path CONVENTION =
            Path.of("buildSrc", "src", "main", "kotlin", "uxm.java-conventions.gradle.kts");

    /** A path a guard opens, as its first three segments. */
    private static final Pattern OPENED =
            Pattern.compile("Path\\.of\\(\"([^\"]+)\"(?:,\\s*\"([^\"]+)\")?(?:,\\s*\"([^\"]+)\")?");

    /** What the test task declares: a directory, or a file. */
    private static final Pattern DECLARED =
            Pattern.compile("inputs\\.(?:dir|file)\\(\"([^\"]+)\"\\)|file\\(\"([^\"]+)\"\\)");

    /** A tree the test task declares, as the patterns it includes. */
    private static final Pattern INCLUDED = Pattern.compile("include\\(([^)]*)\\)");

    /** One quoted pattern inside an include. */
    private static final Pattern QUOTED = Pattern.compile("\"([^\"]+)\"");

    /**
     * Already an input without a line saying so: the resources, which are processed onto the classpath.
     *
     * <p>The tests themselves were on this list, as though compiling them made them inputs. It makes their
     * classes inputs and nothing else. The requirement ratchet reads which test claims which requirement
     * from the javadoc above it, javac drops a javadoc, and a claim taken out of a comment left the task up to
     * date and the ratchet unrun.
     */
    private static final Set<String> ALREADY = Set.of("src/main/resources");

    @Test
    @DisplayName("every root a guard opens is compiled, on the classpath, or declared an input of the test task")
    void everyRootIsAnInput() throws IOException {
        Set<String> declared = new LinkedHashSet<>(ALREADY);
        Matcher line = DECLARED.matcher(Files.readString(CONVENTION, StandardCharsets.UTF_8));
        while (line.find()) {
            declared.add(line.group(1) != null ? line.group(1) : line.group(2));
        }
        Matcher tree = INCLUDED.matcher(Files.readString(CONVENTION, StandardCharsets.UTF_8));
        while (tree.find()) {
            Matcher pattern = QUOTED.matcher(tree.group(1));
            while (pattern.find()) {
                // A pattern names the files under a root, so the root is what is left of it.
                declared.add(pattern.group(1).replaceFirst("^\\*\\*/", "").replaceFirst("/\\*\\*$", ""));
            }
        }

        Set<String> opened = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(GUARDS)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher path = OPENED.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (path.find()) {
                    String root = rootOf(path.group(1), path.group(2), path.group(3));
                    if (root != null) {
                        opened.add(root);
                    }
                }
            }
        }

        List<String> unwatched = new ArrayList<>();
        for (String root : opened) {
            if (declared.stream()
                    .noneMatch(input ->
                            root.equals(input) || root.startsWith(input + "/") || input.startsWith(root + "/"))) {
                unwatched.add(root);
            }
        }

        assertThat(opened)
                .describedAs("no path was found, which is a scan that stopped matching")
                .isNotEmpty();
        assertThat(unwatched)
                .describedAs("a guard reads it and the test task does not know, so a change to it alone leaves the"
                        + " build green without that guard running. Declare it in the test task's inputs.")
                .isEmpty();
    }

    /**
     * The part of the repository a path starts in, or null for one that is relative to something else.
     *
     * <p>Only paths that start at the repository root are roots: {@code src}, {@code docs}, {@code gradle},
     * and the workspace above it. A path like {@code Path.of("adapter", "inbound")} is resolved against one of
     * those and is not a root of its own.
     */
    private static @org.jspecify.annotations.Nullable String rootOf(
            String first,
            @org.jspecify.annotations.Nullable String second,
            @org.jspecify.annotations.Nullable String third) {
        if (!Set.of("src", "docs", "gradle", "buildSrc", "scripts", "..").contains(first)) {
            return null;
        }
        StringBuilder root = new StringBuilder(first);
        for (String segment : new String[] {second, third}) {
            if (segment == null) {
                break;
            }
            root.append('/').append(segment);
        }
        return root.toString();
    }
}
