package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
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
 * Every id a shipped window names is one this plugin registers.
 *
 * <p>A window reaches the code by name and by nothing else. A tile says {@code ["plots:hall-view"]} and
 * the code says {@code bindings.action("plots:hall-view", this::view)}, and the only thing holding the two
 * together is the spelling. Get either wrong and the window opens, draws, and does nothing when it is
 * clicked: the engine logs one unknown reference at startup and the operator reads a file that looks
 * exactly right.
 *
 * <p>This plugin ships ten windows and two editor layouts, which is the largest surface in the estate for
 * a defect nobody can see from either side alone. The same rule found three dead paging actions in
 * uxmAuction the first time it ran there.
 *
 * <p>The check is derived rather than listed: every {@code plots:} token in every shipped layout, asked of
 * the production sources as an exact quoted string. A new binding needs no edit here, and a rename fails
 * on both sides at once. Only our own namespace is read. {@code close}, {@code sound}, {@code perm:},
 * {@code list-sort:} and the rest are the engine's, and it registers them itself.
 */
final class EveryWindowIdIsRegisteredTest {

    /** The namespace this plugin registers under, which is the only one it must answer for. */
    private static final String NAMESPACE = "plots";

    /** Everything an operator may rewrite that can name one of our ids. */
    private static final List<Path> LAYOUTS =
            List.of(Path.of("src", "main", "resources", "menus"), Path.of("src", "main", "resources", "editors"));

    private static final Path SOURCE = Path.of("src", "main", "java");

    private static final Pattern ID = Pattern.compile(NAMESPACE + ":[a-z0-9-]+");

    @Test
    @DisplayName("every id the shipped layouts name is registered in the code")
    void everyidIsRegistered() {
        String sources = sources();
        List<String> unregistered = new ArrayList<>();

        for (String id : idsInLayouts()) {
            if (!sources.contains('"' + id + '"')) {
                unregistered.add(id);
            }
        }

        assertThat(unregistered)
                .describedAs("a layout names an id nothing registers, so the click reaches nothing and the"
                        + " window still draws. Fix the spelling on whichever side is wrong, or register"
                        + " the binding.")
                .isEmpty();
    }

    @Test
    @DisplayName("the scan reads both sides, so it cannot pass by finding nothing")
    void bothsidesAreRead() {
        assertThat(idsInLayouts())
                .describedAs("this plugin ships windows that name their own ids, so finding none is a"
                        + " broken read rather than a clean plugin")
                .hasSizeGreaterThan(10);
        assertThat(sources())
                .describedAs("this plugin registers bindings, so finding none is a broken read")
                .contains("bindings.action(");
    }

    /** Every {@code plots:<id>} token the shipped layouts name, comments included. */
    private static Set<String> idsInLayouts() {
        Set<String> ids = new LinkedHashSet<>();
        for (Path folder : LAYOUTS) {
            for (Path file : under(folder, ".conf")) {
                Matcher found = ID.matcher(read(file));
                while (found.find()) {
                    ids.add(found.group());
                }
            }
        }
        return ids;
    }

    private static String sources() {
        StringBuilder all = new StringBuilder();
        for (Path file : under(SOURCE, ".java")) {
            all.append(read(file)).append('\n');
        }
        return all.toString();
    }

    private static List<Path> under(Path root, String suffix) {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(suffix))
                    .sorted()
                    .toList();
        } catch (IOException unreadable) {
            throw new UncheckedIOException("could not walk " + root, unreadable);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            throw new UncheckedIOException("could not read " + file, unreadable);
        }
    }
}
