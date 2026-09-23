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
     * The one exception, and the terms of it.
     *
     * <p>A window writes {@code list-sort}, {@code has-next} and the rest, so those names are the window syntax's
     * and cannot be ours. The library should answer them and did not, so this plugin does, in one file, and only
     * where the library has not: the release that answers them itself then wins instead of stopping the plugin.
     */
    @Test
    @DisplayName("a name the window syntax fixes is taken in one place, and only when the library has not")
    void aFixedNameIsTakenOnlyWhenFree() throws IOException {
        String controls = Files.readString(
                MAIN.resolve(Path.of("com", "uxplima", "plots", "adapter", "inbound", "gui", "ListControls.java")),
                StandardCharsets.UTF_8);

        assertThat(controls)
                .describedAs("each registration asks the library's registry first")
                .contains("if (!bindings.actions().has(name)) {")
                .contains("if (!bindings.conditions().has(name)) {");
        assertThat(controls.split("bindings\\.(?:action|condition)\\(", -1).length - 1)
                .describedAs("and those two guarded calls are the only registrations in the file")
                .isEqualTo(2);
    }
}
