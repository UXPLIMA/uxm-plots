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
 * Every word a shipped window writes is a word something answers.
 *
 * <p>A window file and a message catalogue both write tokens: {@code %plot_rating%} in a window's own
 * documentation, {@code <hall_contest>} in the line a tile draws. Each of them is answered by a
 * registration made in Java, and a token nobody registered is drawn as itself. The player reads the
 * characters {@code hall_contest} on a golden helmet.
 *
 * <p>That has happened in this plugin already, with the engine's own keys: a player who pressed escape out
 * of a prompt read {@code gui.input.cancelled} in chat, and it was found by playing rather than by a build.
 * The same failure through a different door is a token a window writes and the vocabulary does not hold.
 *
 * <p>The boot warns about it, and the warning is the wrong place for it: it is one line in a console on a
 * server that started successfully, next to whatever else that console is carrying. It belongs here, where
 * a token typed into a file is a red build before anybody ships the jar.
 *
 * <p>The other direction is not checked and should not be. A vocabulary may hold a name no shipped window
 * writes: that name is there for the operator who wants it, which is the whole reason the vocabulary is a
 * list rather than the four words the default files happen to use.
 */
final class EveryWordAWindowWritesIsAnsweredTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path WINDOWS = Path.of("src", "main", "resources", "menus");

    private static final Path MESSAGES = Path.of("src", "main", "resources", "messages");

    private static final Path GUI = MAIN.resolve(Path.of("adapter", "inbound", "gui"));

    private static final List<Path> VOCABULARIES = List.of(
            MAIN.resolve(Path.of("adapter", "outbound", "PlotWords.java")),
            MAIN.resolve(Path.of("adapter", "outbound", "HallWords.java")),
            MAIN.resolve(Path.of("adapter", "outbound", "ShopWords.java")));

    /** What a window file writes: {@code %plot_rating%}. */
    private static final Pattern IN_A_WINDOW = Pattern.compile("%([a-z0-9]+_[a-z0-9_]+)%");

    /** What a tile's line writes: {@code <hall_contest>}. A token always carries an underscore. */
    private static final Pattern IN_A_LINE = Pattern.compile("<([a-z0-9]+_[a-z0-9_]+)>");

    /** What a vocabulary answers: {@code map.put("plot_rating", ...}. */
    private static final Pattern ANSWERED_BY_A_WORD = Pattern.compile("map\\.put\\(\\s*\"([a-z0-9_]+)\"");

    /** What a window answers for itself: {@code private static final String PLACEHOLDER_X = "hall_found";}. */
    private static final Pattern ANSWERED_BY_A_WINDOW =
            Pattern.compile("String PLACEHOLDER_[A-Z_]+\\s*=\\s*\"([a-z0-9_]+)\"");

    /**
     * What the engine answers, which no source of ours holds.
     *
     * <p>Written out rather than read off the library, because the point of the list is that adding to it
     * is a decision: a token that turns out to be the engine's is one line here and a sentence saying so.
     */
    private static final Set<String> THE_ENGINE_ANSWERS = Set.of("max_page");

    @Test
    @DisplayName("every token a window file writes is answered")
    void everyWindowToken() throws IOException {
        Set<String> answered = answered();
        List<String> unanswered = new ArrayList<>();

        for (Path file : filesUnder(WINDOWS, ".conf")) {
            for (String token : tokensIn(Files.readString(file, StandardCharsets.UTF_8), IN_A_WINDOW)) {
                if (!answered.contains(token)) {
                    unanswered.add(file.getFileName() + ": " + token);
                }
            }
        }

        assertThat(unanswered)
                .describedAs("a token nothing registers is drawn as itself, so the player reads the"
                        + " characters of its name on an item. The window file's own table of tokens is"
                        + " read too, because a documented token nothing answers is a lie an operator"
                        + " will act on.")
                .isEmpty();
    }

    @Test
    @DisplayName("every token a message a window draws writes is answered")
    void everyLineToken() throws IOException {
        Set<String> answered = answered();
        List<String> unanswered = new ArrayList<>();

        for (Path file : filesUnder(MESSAGES, ".conf")) {
            for (String token : tokensIn(Files.readString(file, StandardCharsets.UTF_8), IN_A_LINE)) {
                if (!answered.contains(token)) {
                    unanswered.add(file.getFileName() + ": " + token);
                }
            }
        }

        assertThat(unanswered)
                .describedAs("a tile's line is a message key, and a token in it is resolved by the same"
                        + " registration. A translator who copies a token wrongly breaks one language and"
                        + " nothing says which.")
                .isEmpty();
    }

    @Test
    @DisplayName("the answers are really found, so a clean pass is not an empty list")
    void theanswersAreFound() throws IOException {
        assertThat(answered())
                .describedAs("if the scan stopped finding registrations, both tests above would pass by"
                        + " having nothing to compare against, which is the way a guard dies quietly")
                .contains("plot_rating", "hall_contest", "shop_word", "note_author", "hall_found");
    }

    /** Every token name anything in this plugin registers. */
    private static Set<String> answered() throws IOException {
        Set<String> found = new LinkedHashSet<>(THE_ENGINE_ANSWERS);
        for (Path vocabulary : VOCABULARIES) {
            found.addAll(tokensIn(Files.readString(vocabulary, StandardCharsets.UTF_8), ANSWERED_BY_A_WORD));
        }
        for (Path window : filesUnder(GUI, ".java")) {
            found.addAll(tokensIn(Files.readString(window, StandardCharsets.UTF_8), ANSWERED_BY_A_WINDOW));
        }
        return found;
    }

    private static List<String> tokensIn(String text, Pattern pattern) {
        List<String> found = new ArrayList<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }

    private static List<Path> filesUnder(Path folder, String suffix) throws IOException {
        try (Stream<Path> walk = Files.walk(folder)) {
            return walk.filter(path -> path.toString().endsWith(suffix))
                    .sorted()
                    .toList();
        }
    }
}
