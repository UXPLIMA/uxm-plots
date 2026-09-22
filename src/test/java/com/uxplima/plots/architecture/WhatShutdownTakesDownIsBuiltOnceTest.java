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
 * Whatever {@code shutdown} takes down is built once, because it keeps one handle to take it down with.
 *
 * <p>The module holds a teardown in a field: the anvil listener, the chat prompt's listeners, a task. A
 * helper that installs something and stores its handle in that field can only be called once. A second
 * call installs a second one and overwrites the handle to the first, and {@code shutdown} then takes down
 * the second and leaves the first running.
 *
 * <p>It was real. The text prompt's helper said it was built on demand and once, and the two editors each
 * called it, so one anvil listener and one pair of chat listeners outlived every shutdown. Both editors take
 * the same prompt now, and this asks it of every helper that fills a field {@code shutdown} empties.
 */
final class WhatShutdownTakesDownIsBuiltOnceTest {

    private static final Path MODULE =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "bootstrap", "PluginModule.java");

    /** A private method, with the whitespace collapsed to single spaces: its type, its name, its bracket. */
    private static final Pattern HELPER = Pattern.compile("private [A-Za-z0-9_.<>?,@ ]+? ([a-z][A-Za-z0-9]*)\\(");

    /** A field the helper fills. */
    private static final Pattern FILLS = Pattern.compile("this\\.([a-z][A-Za-z0-9]*)=");

    @Test
    @DisplayName("a helper that fills a field shutdown empties is called once")
    void everyTeardownIsBuiltOnce() throws IOException {
        String raw = Files.readString(MODULE, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
        String code = raw.replaceAll("\\s+", " ");
        String shutdown = bodyOf(code, "void shutdown()");
        Set<String> emptied = emptiedBy(shutdown);
        List<String> twice = new ArrayList<>();
        int helpers = 0;

        Matcher declared = HELPER.matcher(code);
        while (declared.find()) {
            String name = declared.group(1);
            String body = bodyOf(code, declared.group(0), declared.start());
            Matcher filled = FILLS.matcher(body.replace(" ", ""));
            boolean fillsATeardown = false;
            while (filled.find()) {
                if (emptied.contains(filled.group(1))) {
                    fillsATeardown = true;
                }
            }
            if (!fillsATeardown) {
                continue;
            }
            helpers++;
            int calls = callsOf(code, name) - 1;
            if (calls > 1) {
                twice.add(name + " is called " + calls + " times");
            }
        }

        assertThat(emptied)
                .describedAs("shutdown empties no field, which is a pattern that stopped matching")
                .isNotEmpty();
        assertThat(helpers)
                .describedAs("no helper fills a teardown field, which is a pattern that stopped matching")
                .isPositive();
        assertThat(twice)
                .describedAs("a second call installs a second one and overwrites the handle to the first,"
                        + " so shutdown takes one down and leaves the other running")
                .isEmpty();
    }

    /** The fields shutdown sets back to null, which is how it says it took them down. */
    private static Set<String> emptiedBy(String shutdown) {
        Set<String> found = new LinkedHashSet<>();
        Matcher nulled = Pattern.compile("([a-z][A-Za-z0-9]*) ?= ?null;").matcher(shutdown);
        while (nulled.find()) {
            found.add(nulled.group(1));
        }
        return found;
    }

    /** How often a name is followed by an opening bracket, its own declaration included. */
    private static int callsOf(String code, String name) {
        Matcher calls = Pattern.compile("(?<![A-Za-z0-9_.])" + Pattern.quote(name) + " ?\\(")
                .matcher(code);
        int count = 0;
        while (calls.find()) {
            count++;
        }
        return count;
    }

    private static String bodyOf(String code, String signature) {
        return bodyOf(code, signature, code.indexOf(signature));
    }

    private static String bodyOf(String code, String signature, int at) {
        assertThat(at).describedAs("'%s' is not in the module", signature).isNotNegative();
        int open = code.indexOf('{', at + signature.length());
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
        throw new IllegalStateException(signature + " has no closing brace");
    }
}
