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
 * Every condition and action this plugin registers is named in its own space.
 *
 * <p>uxmLib 0.111.0 registers {@code perm} itself, from {@code MenuBasics.register}, because the loader turns
 * every {@code permission = "..."} shorthand into it and nothing answered it before. The registry refuses a
 * second registration of one id, so a plugin that had answered {@code perm} for itself would stop on enable
 * the day it took that release. This plugin never did: its own gate is {@code plots:holds}. Held here so it
 * never starts, for {@code perm} and for any bare name the library may claim next.
 */
final class NoConditionTakesALibraryNameTest {

    private static final Path MAIN = Path.of("src", "main", "java");

    /** A condition or an action registered under a name written out as a string. */
    private static final Pattern REGISTERED = Pattern.compile("\\.(?:condition|action)\\(\\s*\"([^\"]+)\"");

    /** A condition or an action registered under a constant, whose value is read from the same file. */
    private static final Pattern BY_CONSTANT = Pattern.compile("\\.(?:condition|action)\\(\\s*([A-Z_]+)\\s*,");

    private static final Pattern CONSTANT = Pattern.compile("static final String ([A-Z_]+)\\s*=\\s*\"([^\"]+)\"");

    @Test
    @DisplayName("every condition and action this plugin registers carries its own namespace")
    void everyNameIsOurs() throws IOException {
        List<String> names = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file, StandardCharsets.UTF_8);
                Matcher written = REGISTERED.matcher(code);
                while (written.find()) {
                    names.add(written.group(1));
                }
                java.util.Map<String, String> constants = new java.util.HashMap<>();
                Matcher constant = CONSTANT.matcher(code);
                while (constant.find()) {
                    constants.put(constant.group(1), constant.group(2));
                }
                Matcher named = BY_CONSTANT.matcher(code);
                while (named.find()) {
                    if (constants.containsKey(named.group(1))) {
                        names.add(constants.get(named.group(1)));
                    }
                }
            }
        }

        assertThat(names)
                .describedAs("no registration was found, which is a scan that stopped matching")
                .hasSizeGreaterThan(20);
        assertThat(names)
                .describedAs("a bare name is the library's to take, and it refuses a second registration of one,"
                        + " so the plugin would stop on enable the day the library claimed it")
                .allMatch(name -> name.startsWith("plots:"));
    }

    /**
     * The names a window's syntax fixes are the library's, and this plugin takes none of them.
     *
     * <p>A window writes {@code list-sort}, {@code has-next} and the rest, so those names can never be ours. uxmLib
     * did not answer them until 0.130.0, and this plugin answered them itself in the meantime, in one file and only
     * where the library had not. The library answers them now, so that file is gone, and a registration of one of
     * them anywhere here would be the second registration the registry refuses.
     */
    @Test
    @DisplayName("no name the window syntax fixes is registered here, because the library answers them")
    void noFixedNameIsTakenHere() throws IOException {
        List<String> taken = new ArrayList<>();
        Pattern fixed = Pattern.compile(
                "\\.(?:condition|action)\\(\\s*(?:\"(?:list-sort|list-filter|list-search|has-next|has-previous|has-prev)\"|"
                        + "ListControlSyntax\\.(?:SORT|FILTER|SEARCH)_ACTION)");
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (fixed.matcher(Files.readString(file, StandardCharsets.UTF_8))
                        .find()) {
                    taken.add(file.getFileName().toString());
                }
            }
        }

        assertThat(taken)
                .describedAs("the library answers these; a second registration stops the plugin")
                .isEmpty();
        assertThat(fixed.matcher("bindings.condition(\"has-next\", (c, a) -> true)")
                        .find())
                .isTrue();
    }
}
