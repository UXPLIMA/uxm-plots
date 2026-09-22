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
 * Every word under a command can be renamed, aliased and disabled, and the shipped file shows it.
 *
 * <p>{@code commands.conf} opens by promising an operator they can rename, alias or disable any command
 * without touching the code. It listed three roots, and all one hundred and four branches under them were
 * compiled in.
 *
 * <p>A branch keeps that promise only when it carries {@code @FromConfig}. The library registers its
 * replacer for that annotation alone and rewrites it into the {@code @Subcommand} the DSL expects, so a
 * bare {@code @Subcommand} is a word the file cannot reach: the rename does nothing, {@code enabled =
 * false} leaves the word in the tree, and neither says anything. An operator who tried it would conclude
 * the file was for roots only, which is what the file used to be.
 *
 * <p>The empty path is the exception and the only one. {@code @Subcommand("")} marks the method that runs
 * when a player types the command and nothing after it, so it names no word and there is nothing for a
 * file to rename.
 *
 * <p><b>Showing it matters as much as allowing it.</b> A branch the shipped file never lists is a branch
 * an operator cannot find, and finding it would mean reading our source. So every key is asked of the
 * file as well.
 */
final class EveryBranchIsConfigurableTest {

    private static final Path COMMANDS =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "command");

    private static final Path SHIPPED = Path.of("src", "main", "resources", "commands.conf");

    /** A branch the file cannot reach: a bare {@code @Subcommand} naming a word. */
    private static final Pattern COMPILEDIN = Pattern.compile("@Subcommand\\(\\s*(?:value\\s*=\\s*)?\"([^\"]+)\"");

    /** A root the file cannot reach: a handler carrying the produced annotation itself. */
    private static final Pattern COMPILEDROOT = Pattern.compile("(?m)^@Command\\([^)]*\"([^\"]+)\"");

    /** A branch the file can reach, by the key it is named under. */
    private static final Pattern CONFIGURED =
            Pattern.compile("@FromConfig\\(\\s*value\\s*=\\s*\"([^\"]+)\"", Pattern.DOTALL);

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    private static List<Path> handlers() throws IOException {
        try (Stream<Path> files = Files.list(COMMANDS)) {
            return files.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList();
        }
    }

    @Test
    @DisplayName("no branch and no root is compiled in")
    void nothingIsCompiledIn() throws IOException {
        List<String> compiled = new ArrayList<>();

        for (Path handler : handlers()) {
            String code = codeOf(handler);
            Matcher branch = COMPILEDIN.matcher(code);
            while (branch.find()) {
                compiled.add(handler.getFileName() + ": " + branch.group(1));
            }
            Matcher root = COMPILEDROOT.matcher(code);
            while (root.find()) {
                compiled.add(handler.getFileName() + ": /" + root.group(1));
            }
        }

        assertThat(compiled)
                .describedAs("a bare @Subcommand is a word commands.conf cannot reach. The rename does"
                        + " nothing, enabled = false leaves it in the tree, and neither says anything."
                        + " Write it as @FromConfig(value = \"key\", fallbackName = \"word\").")
                .isEmpty();
    }

    @Test
    @DisplayName("every branch the code names is one the shipped file lists")
    void theshippedFileListsThemAll() throws IOException {
        String shipped = Files.readString(SHIPPED, StandardCharsets.UTF_8);
        List<String> hidden = new ArrayList<>();

        for (String key : branchKeys()) {
            if (!shipped.contains(key)) {
                hidden.add(key);
            }
        }

        assertThat(hidden)
                .describedAs("a branch the shipped file never lists is a branch an operator cannot find"
                        + " without reading our source. Allowing a rename nobody knows about is not"
                        + " allowing it.")
                .isEmpty();
    }

    @Test
    @DisplayName("the scan reads the handlers, so it cannot pass by finding nothing")
    void thescanReadsTheHandlers() throws IOException {
        assertThat(handlers()).hasSizeGreaterThan(3);
        assertThat(branchKeys())
                .describedAs("this plugin has a hundred branches, so finding a handful is a broken read")
                .hasSizeGreaterThan(90);
    }

    /**
     * Every key a branch is named under, which is what the file writes on the left.
     *
     * <p>A quoted value only. The three roots write theirs as a constant, {@code value =
     * PlotCommand.KEY}, so they are not swept up here and no special case is needed to keep them out.
     * The day somebody writes a root's key as a literal, this asks the file to list it, which is right:
     * the file lists the roots too.
     */
    private static Set<String> branchKeys() throws IOException {
        Set<String> keys = new LinkedHashSet<>();
        for (Path handler : handlers()) {
            Matcher named = CONFIGURED.matcher(codeOf(handler));
            while (named.find()) {
                keys.add(named.group(1));
            }
        }
        return keys;
    }
}
