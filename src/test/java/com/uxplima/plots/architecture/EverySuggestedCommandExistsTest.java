package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every command a line tells a player to type is a command the plugin has.
 *
 * <p>The scorecard told a voter to type {@code /uxmplots contest tour}, and the contest window told somebody
 * who wanted to enter to type {@code /uxmplots contest enter}. The contest commands have their own root, so
 * both answers were a command the server did not know, handed to a player at the moment they were trying to
 * do something. The two lines now ask commands.conf for the names; this holds the rest to the shipped ones.
 */
final class EverySuggestedCommandExistsTest {

    private static final Path COMMANDS = Path.of("src", "main", "resources", "commands.conf");
    private static final Path MESSAGES = Path.of("src", "main", "resources", "messages");
    private static final Path MAIN = Path.of("src", "main", "java");

    /** A command a line spells out: a root this plugin might own, then the word after it. */
    private static final Pattern SUGGESTED = Pattern.compile("/(plot|plots|contest|contests|uxmplots)(?: ([a-z-]+))?");

    @Test
    @DisplayName("every command a message or the code spells out is a root and a branch the plugin ships")
    void everySuggestionIsReal() throws IOException {
        Map<String, Set<String>> firstWords = roots();
        List<String> ghosts = new ArrayList<>();
        for (Path file : files()) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            Matcher found = SUGGESTED.matcher(file.toString().endsWith(".java") ? literalsOf(text) : text);
            while (found.find()) {
                Set<String> branches = firstWords.get(found.group(1));
                String word = found.group(2);
                if (branches == null || (word != null && !branches.contains(word))) {
                    ghosts.add(file.getFileName() + ": " + found.group());
                }
            }
        }

        assertThat(firstWords)
                .describedAs("no root was read, which is a file that moved")
                .isNotEmpty();
        assertThat(ghosts)
                .describedAs("a line that tells a player to type a command the server does not know is a line"
                        + " that sends them to an error at the moment they were trying to do something")
                .isEmpty();
    }

    /** Every root's name and aliases, each with the first word of every branch it ships. */
    private static Map<String, Set<String>> roots() throws IOException {
        ConfigurationNode commands =
                HoconConfigurationLoader.builder().path(COMMANDS).build().load().node("commands");
        Map<String, Set<String>> found = new HashMap<>();
        for (ConfigurationNode root : commands.childrenMap().values()) {
            Set<String> words = new HashSet<>();
            for (ConfigurationNode branch :
                    root.node("subcommands").childrenMap().values()) {
                words.add(branch.node("name").getString("").split(" ", -1)[0]);
            }
            found.put(root.node("name").getString(""), words);
            for (ConfigurationNode alias : root.node("aliases").childrenList()) {
                found.put(alias.getString(""), words);
            }
        }
        return found;
    }

    /** The string literals of a source file, which is where a line a player reads could be spelt. */
    private static String literalsOf(String code) {
        StringBuilder literals = new StringBuilder();
        Matcher literal = Pattern.compile("\"([^\"\\\\]*)\"").matcher(code);
        while (literal.find()) {
            literals.append(literal.group(1)).append('\n');
        }
        return literals.toString();
    }

    private static List<Path> files() throws IOException {
        List<Path> found = new ArrayList<>();
        try (Stream<Path> catalogues = Files.list(MESSAGES)) {
            found.addAll(
                    catalogues.filter(path -> path.toString().endsWith(".conf")).toList());
        }
        try (Stream<Path> sources = Files.walk(MAIN)) {
            found.addAll(
                    sources.filter(path -> path.toString().endsWith(".java")).toList());
        }
        return found;
    }
}
