package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import com.uxplima.uxmlib.condition.action.ActionParser;
import com.uxplima.uxmlib.condition.action.ActionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every effect line this plugin ships is one the action engine can read.
 *
 * <p>An effect list is the operator's own, and {@code Effects} hands it to {@code ActionList.parse} whole.
 * A line the parser refuses throws, the runner catches it, and the whole list is dropped: the plugin then
 * falls back to its own catalogue line, which looks like working software. So a wrong line is not a
 * crash, it is a feature quietly doing something else, and the operator's words never appear.
 *
 * <p>It shipped that way. The follow notices and the two vote lines were written {@code "message: ..."}
 * and {@code "sound: NAME:1:1.6"}, which is neither the engine's grammar nor this plugin's: the same file
 * writes {@code "[message] ..."} and {@code "[sound] NAME 0.7 1.4"} thirty lines earlier, and the comment
 * at the top of the file documents that form. Eight lines on every server that installed this plugin did
 * nothing at all.
 *
 * <p>Two questions are asked of every string in every shipped list. A line that starts with a bracket is
 * an action and must parse. A line that starts with a verb and a colon is the old grammar, which parses
 * nowhere and is the shape the defect took. The verbs come from {@link ActionType} rather than a list
 * written here, so a verb added to the library is covered the day it lands.
 *
 * <p>{@code menus/} and {@code editors/} are left out on purpose. The menu engine reads its own
 * {@code sound:NAME volume pitch} binding in a spec, which is correct there and is not this grammar.
 * {@code messages/} is wording and holds no actions at all.
 */
final class EveryEffectLineIsReadableTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    /** The directories whose lists are written in another grammar, or in none. */
    private static final List<String> NOT_ACTION_FILES = List.of("menus", "editors", "messages");

    /** An action that shows a player words, and the rest of the line after it. */
    private static final java.util.regex.Pattern TEXT_ACTION =
            java.util.regex.Pattern.compile("\\[(message|title|subtitle|actionbar|bossbar|broadcast)\\]\\s*(.*)");

    /** A quoted action line inside a comment, such as {@code #     "[sound] NAME 0.6 0.8"}. */
    private static final java.util.regex.Pattern COMMENTED_EXAMPLE =
            java.util.regex.Pattern.compile("^\\s*#\\s*\"(\\[[a-z-]+\\][^\"]*)\"\\s*,?\\s*$");

    @Test
    @DisplayName("a shipped line that starts with a bracket is one the engine can read")
    void everyBracketedLineParses() throws IOException, ConfigurateException {
        List<String> unreadable = new ArrayList<>();
        for (Line line : shippedListLines()) {
            if (!line.text().stripLeading().startsWith("[")) {
                continue;
            }
            try {
                ActionParser.parse(line.text());
            } catch (IllegalArgumentException refused) {
                unreadable.add(line + " (" + refused.getMessage() + ")");
            }
        }

        assertThat(unreadable)
                .describedAs("a line the engine cannot read takes its whole list down, and quietly")
                .isEmpty();
    }

    @Test
    @DisplayName("every text a shipped line shows is a key, and every language has its line")
    void everyShippedTextIsAKey() throws IOException, ConfigurateException {
        List<String> written = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        for (Line line : shippedListLines()) {
            java.util.regex.Matcher text = TEXT_ACTION.matcher(line.text().strip());
            if (!text.matches()) {
                continue;
            }
            String shown = text.group(2).contains("|")
                    ? text.group(2)
                            .substring(text.group(2).lastIndexOf('|') + 1)
                            .strip()
                    : text.group(2).strip();
            if (shown.startsWith("@")) {
                keys.add(shown.substring(1));
            } else {
                written.add(line.toString());
            }
        }
        // The report thanks, the follow notices, the vote lines and the example contest's fanfare were English
        // sentences in the files, so a Turkish player read English at every one of them.
        assertThat(written)
                .describedAs("name the words as @effect.<name> and write them in every language")
                .isEmpty();
        assertThat(keys)
                .describedAs("this plugin ships text lines; none found is a broken scan")
                .hasSizeGreaterThan(5);

        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("messages"))) {
            for (Path language :
                    files.filter(path -> path.toString().endsWith(".conf")).toList()) {
                ConfigurationNode root = HoconConfigurationLoader.builder()
                        .path(language)
                        .build()
                        .load();
                for (String key : keys) {
                    if (root.node((Object[]) key.split("\\.")).virtual()) {
                        missing.add(language.getFileName() + " " + key);
                    }
                }
            }
        }
        assertThat(missing).isEmpty();
    }

    @Test
    @DisplayName("an example a file shows in a comment is one the engine can read once it is uncommented")
    void everyCommentedExampleParses() throws IOException {
        List<String> unreadable = new ArrayList<>();
        int seen = 0;
        for (Path file : actionFiles()) {
            for (String line : Files.readAllLines(file, java.nio.charset.StandardCharsets.UTF_8)) {
                java.util.regex.Matcher example = COMMENTED_EXAMPLE.matcher(line);
                if (!example.matches()) {
                    continue;
                }
                seen++;
                try {
                    ActionParser.parse(example.group(1));
                } catch (IllegalArgumentException refused) {
                    unreadable.add(
                            RESOURCES.relativize(file) + ": " + example.group(1) + " (" + refused.getMessage() + ")");
                }
            }
        }

        // An operator uncomments an example as it stands, and since uxmLib 0.137 a line the parser refuses fails the
        // load of the whole file rather than quietly doing nothing.
        assertThat(seen)
                .describedAs("config.conf shows refusal examples; finding none is a broken scan")
                .isPositive();
        assertThat(unreadable).isEmpty();
    }

    @Test
    @DisplayName("no shipped line is written in the verb-and-colon grammar the engine never had")
    void noLineUsesTheOldGrammar() throws IOException, ConfigurateException {
        List<String> old = new ArrayList<>();
        for (Line line : shippedListLines()) {
            String text = line.text().stripLeading();
            for (ActionType type : ActionType.values()) {
                if (text.toLowerCase(Locale.ROOT).startsWith(type.prefix() + ":")) {
                    old.add(line + " (write it as [" + type.prefix() + "] instead)");
                }
            }
        }

        assertThat(old)
                .describedAs("the engine reads [verb] payload; verb: payload parses nowhere")
                .isEmpty();
    }

    @Test
    @DisplayName("both halves read something, so neither can pass by finding nothing")
    void theScanFindsTheLinesItIsAbout() throws IOException, ConfigurateException {
        List<Line> lines = shippedListLines();

        assertThat(lines)
                .describedAs("this plugin ships list after list of strings; finding none is a broken scan")
                .hasSizeGreaterThan(20);
        assertThat(lines.stream()
                        .filter(line -> line.text().stripLeading().startsWith("["))
                        .toList())
                .describedAs("this plugin ships effect lines; finding none is a broken scan")
                .hasSizeGreaterThan(5);
    }

    /** Every string in every list in every shipped file that holds actions, with the file it came from. */
    private static List<Line> shippedListLines() throws IOException, ConfigurateException {
        List<Line> lines = new ArrayList<>();
        for (Path file : actionFiles()) {
            collect(
                    HoconConfigurationLoader.builder().path(file).build().load(),
                    RESOURCES.relativize(file).toString(),
                    lines);
        }
        return lines;
    }

    // A list may hold maps rather than strings: a contest's rungs are a list of blocks, and each block
    // holds an effects list of its own. So a list is walked child by child, a string child is a line and
    // anything else is descended into, rather than asking the whole list for strings and being refused.
    private static void collect(ConfigurationNode node, String file, List<Line> lines) {
        if (node.isMap()) {
            for (ConfigurationNode child : node.childrenMap().values()) {
                collect(child, file, lines);
            }
            return;
        }
        if (node.isList()) {
            for (ConfigurationNode child : node.childrenList()) {
                if (child.raw() instanceof String text) {
                    lines.add(new Line(file, text));
                } else {
                    collect(child, file, lines);
                }
            }
        }
    }

    private static List<Path> actionFiles() throws IOException {
        try (Stream<Path> files = Files.walk(RESOURCES)) {
            return files.filter(path -> path.getFileName().toString().endsWith(".conf"))
                    .filter(path -> NOT_ACTION_FILES.stream()
                            .noneMatch(folder -> RESOURCES.relativize(path).startsWith(folder)))
                    .sorted()
                    .toList();
        }
    }

    /** One shipped string and the file it is in, so a failure names the file the operator would open. */
    private record Line(String file, String text) {

        @Override
        public String toString() {
            return file + ": " + text;
        }
    }
}
