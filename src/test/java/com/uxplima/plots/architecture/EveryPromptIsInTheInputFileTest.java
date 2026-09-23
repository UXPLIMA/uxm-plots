package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every place this plugin asks somebody to type is named in the file that says how it asks.
 *
 * <p>No such file shipped. The editors asked through an anvil and the search buttons, once they worked, opened an
 * anvil with no title, and an operator had nothing to read that told them a prompt could be a chat line or a sign.
 * A point the file does not name still works, on the default mode, but it is a point nobody can find.
 */
final class EveryPromptIsInTheInputFileTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    private static final Path MAIN = Path.of("src", "main", "java");

    /** An editor's input point, as its constant is written. */
    private static final Pattern EDITOR_KEY = Pattern.compile("INPUT_KEY\\s*=\\s*\"([^\"]+)\"");

    /** A window's search button: {@code list-search:<list>:<key>}, where the key is the input point. */
    private static final Pattern SEARCH = Pattern.compile("list-search:[a-z-]+:[a-z-]+:([a-z-]+)");

    @Test
    @DisplayName("every input point the code and the windows use has a mode in text-input.conf")
    void everyPointIsNamed() throws IOException {
        Set<String> points = new LinkedHashSet<>();
        collect(MAIN, ".java", EDITOR_KEY, points);
        collect(RESOURCES.resolve("menus"), ".conf", SEARCH, points);
        assertThat(points)
                .describedAs("two editors and a search button at least; finding fewer is a broken scan")
                .hasSizeGreaterThanOrEqualTo(3);

        var modes = HoconConfigurationLoader.builder()
                .path(RESOURCES.resolve("text-input.conf"))
                .build()
                .load()
                .node("modes");
        assertThat(points)
                .describedAs("a prompt the file does not name is one an operator cannot find to change")
                .allMatch(point -> !modes.node(point).virtual());
    }

    private static void collect(Path root, String suffix, Pattern pattern, Set<String> into) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(suffix)).toList()) {
                Matcher found = pattern.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (found.find()) {
                    into.add(found.group(1));
                }
            }
        }
    }
}
