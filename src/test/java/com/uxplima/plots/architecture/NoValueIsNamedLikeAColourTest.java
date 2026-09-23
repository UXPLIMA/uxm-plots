package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Fails when a value the code fills in is named after a colour of the theme.
 *
 * <p>The theme turns {@code <value>} and {@code <level>} into colours before any value is filled in, so a value
 * called {@code value} or {@code level} was painted away. "Fall damage is now here" said nothing about what it
 * now was, and "This plot is at level , on 40 points" left the one number out. Nothing threw and nothing was
 * logged. A bot on a scratch server read the first, and this list found the second.
 */
final class NoValueIsNamedLikeAColourTest {

    private static final Path SOURCE_ROOT = Path.of("src", "main", "java");
    private static final Path THEME = Path.of("src", "main", "resources", "theme.conf");

    private static final Pattern FILLED = Pattern.compile("Text\\.(?:placeholder|component)\\(\\s*\"([a-z0-9_-]+)\"");

    @Test
    @DisplayName("no value the code fills in has the name of a colour in the theme")
    void noValueIsAColour() throws IOException {
        Set<String> roles = roles();
        Set<String> clashes = new TreeSet<>();
        for (String name : filled()) {
            if (roles.contains(name)) {
                clashes.add(name);
            }
        }

        assertThat(roles).describedAs("the theme names its colours under roles").contains("value", "body");
        assertThat(clashes)
                .describedAs("the colour is painted first and the value is lost. Give the value another name")
                .isEmpty();
    }

    @Test
    @DisplayName("the scan finds a value written over two lines")
    void theScanCanSeeOne() {
        assertThat(names("Text.placeholder(\n        \"state\", on)\nText.component(\"source\", x)"))
                .containsExactly("source", "state");
    }

    private static Set<String> roles() throws IOException {
        ConfigurationNode theme =
                HoconConfigurationLoader.builder().path(THEME).build().load();
        Set<String> roles = new TreeSet<>();
        theme.node("roles").childrenMap().keySet().forEach(key -> roles.add(String.valueOf(key)));
        return roles;
    }

    private static Set<String> filled() throws IOException {
        Set<String> names = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(SOURCE_ROOT)) {
            List<Path> files =
                    sources.filter(path -> path.toString().endsWith(".java")).toList();
            for (Path file : files) {
                names.addAll(names(Files.readString(file, StandardCharsets.UTF_8)));
            }
        }
        return names;
    }

    private static Set<String> names(String source) {
        Set<String> names = new TreeSet<>();
        Matcher matcher = FILLED.matcher(source);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }
}
