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
 * Every placeholder this plugin answers is one an operator can find.
 *
 * <p>A placeholder is the one thing this plugin offers that has no window, no command and no file. It is
 * read out of a scoreboard config an operator wrote in another plugin, which means the only way they can
 * ever learn it exists is from a list. A placeholder that answers and is on no list is a feature nobody
 * will use, and nothing at runtime says so: an operator who types one that does not exist sees exactly
 * what they see when they never knew to type it.
 *
 * <p>So the list is the table in {@code PlotPlaceholders}, and this holds the two halves against each
 * other: every name the provider answers has a row, and every row names something it answers. The second
 * half matters as much: a row for a placeholder that was renamed is worse than no row, because an operator
 * follows it and gets nothing.
 *
 * <p>The vocabulary this plugin shares with its windows is read from {@code PlotWords} rather than from the
 * provider, because that is where it is written.
 */
final class EveryPlaceholderIsDocumentedTest {

    private static final Path PROVIDER =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "outbound", "PlotPlaceholders.java");

    private static final Path VOCABULARY =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "outbound", "PlotWords.java");

    /** A row of the table: {@code %uxmplots_plot_id%}. */
    private static final Pattern DOCUMENTED = Pattern.compile("%uxmplots_([a-z0-9_]+)%");

    /** A name the vocabulary answers: {@code map.put("plot_id", ...)}. */
    private static final Pattern IN_VOCABULARY = Pattern.compile("map\\.put\\(\\s*\"([a-z0-9_]+)\"");

    /** A name the provider answers itself: {@code case "owned" ->}. */
    private static final Pattern IN_PROVIDER = Pattern.compile("case\\s+\"([a-z0-9_]+)\"");

    /**
     * Where the provider decides what a whole placeholder is.
     *
     * <p>Only this switch counts. A placeholder that takes parameters, {@code board_rating_1_name}, is
     * read apart and its parts are decided in a switch of their own, and those parts are not placeholders:
     * nobody writes {@code %uxmplots_name%}. Scanning the whole file read them as three undocumented ones.
     */
    private static final String THE_SWITCH = "return switch (name) {";

    @Test
    @DisplayName("every placeholder the provider answers has a row in the table an operator reads")
    void everyplaceholderIsDocumented() throws IOException {
        Set<String> documented = documented();
        List<String> hidden = new ArrayList<>();

        for (String name : answered()) {
            if (!documented.contains(name)) {
                hidden.add(name);
            }
        }

        assertThat(hidden)
                .describedAs("A placeholder is the one thing this plugin offers with no window, no command"
                        + " and no file: the only way an operator learns it exists is the table. Add the row,"
                        + " or take the placeholder out.")
                .isEmpty();
    }

    @Test
    @DisplayName("every row in the table names a placeholder the provider answers")
    void everyrowIsAnswered() throws IOException {
        Set<String> answered = answered();
        List<String> promised = new ArrayList<>();

        for (String name : documented()) {
            if (!answered.contains(name)) {
                promised.add(name);
            }
        }

        assertThat(promised)
                .describedAs("A row for a placeholder nothing answers is worse than no row: an operator"
                        + " follows it, gets an empty line, and has no way to tell that from their own typo.")
                .isEmpty();
    }

    @Test
    @DisplayName("both sides were really read, so a clean pass is not two empty scans")
    void bothsidesWereRead() throws IOException {
        assertThat(answered())
                .describedAs("this plugin answers placeholders, so a scan that finds none is broken")
                .hasSizeGreaterThan(5);
        assertThat(documented())
                .describedAs("the table has rows, so a scan that finds none is broken")
                .hasSizeGreaterThan(5);
    }

    /** Every name the provider answers, which is the shared vocabulary plus its own. */
    private static Set<String> answered() throws IOException {
        Set<String> found = new LinkedHashSet<>();
        collect(IN_VOCABULARY, Files.readString(VOCABULARY, StandardCharsets.UTF_8), found);
        String provider = Files.readString(PROVIDER, StandardCharsets.UTF_8);
        int from = provider.indexOf(THE_SWITCH);
        assertThat(from)
                .describedAs("the provider decides what a placeholder is in one switch, so a read that"
                        + " cannot find it is a broken read rather than a provider without one")
                .isPositive();
        collect(IN_PROVIDER, provider.substring(from, provider.indexOf("};", from)), found);
        // The contest fields, answered by ContestWords behind the contest_ prefix. Read off its own list, which
        // is the list it answers, so a field added there has to be documented here and one taken out cannot
        // be left in the table.
        for (String field : com.uxplima.plots.adapter.outbound.ContestWords.FIELDS) {
            found.add("contest_" + field);
        }
        return found;
    }

    /** Every name the table shows. */
    private static Set<String> documented() throws IOException {
        Set<String> found = new LinkedHashSet<>();
        collect(DOCUMENTED, Files.readString(PROVIDER, StandardCharsets.UTF_8), found);
        return found;
    }

    private static void collect(Pattern pattern, String source, Set<String> into) {
        Matcher found = pattern.matcher(source);
        while (found.find()) {
            into.add(found.group(1));
        }
    }
}
