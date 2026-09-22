package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every cross boundary switch is read by something, and every switch an operator can see is one we have.
 *
 * <p>A switch that reads nothing is the worst kind of setting there is. It is documented, it is in the
 * file, an operator turns it off because a redstone world needs it off, and nothing changes. There is no
 * error and nothing in a log; the plugin simply goes on doing the thing they asked it to stop. The only way
 * to find out is to test it in game, and the only reason anybody would is that they already suspect.
 *
 * <p>This plugin shipped one. {@code cross-boundary.dispensers} was in the record, in the reader and in the
 * file, and no listener had ever read it: a dispenser could empty across a plot line for as long as that
 * switch had existed, and turning it on or off did exactly the same nothing.
 *
 * <p>The other direction is here for the same reason turned round. A line in the file that is not a switch
 * is a line an operator writes and nothing reads, which is the same lie arriving from the other side.
 *
 * <p>The list of switches is read off the record, so a switch added on a Tuesday is demanded on the
 * Tuesday.
 *
 * <p>Requirement seventeen: the cross boundary layer, each with its own switch. Thirteen things, thirteen
 * lines, and the two directions below are what keeps them matched.
 */
final class EverySwitchSwitchesSomethingTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** Where the switches are declared. */
    private static final Path SETTINGS = MAIN.resolve(Path.of("adapter", "outbound", "PluginSettings.java"));

    /** Where they are meant to be read. */
    private static final Path LISTENER =
            MAIN.resolve(Path.of("adapter", "inbound", "listener", "BoundaryListener.java"));

    /** What an operator reads. */
    private static final Path CONFIG = Path.of("src", "main", "resources", "config.conf");

    /** A component of the record: {@code boolean stickyPistons,}. */
    private static final Pattern DECLARED = Pattern.compile("boolean\\s+([a-zA-Z]+)\\s*[,)]");

    /** A line of the block: {@code sticky-pistons  = true}. */
    private static final Pattern WRITTEN = Pattern.compile("(?m)^\\s*([a-z][a-z-]*)\\s*=");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One brace-counted block, so a search happens in the smallest thing that can hold the answer. */
    private static String blockOf(String text, String opening) {
        int at = text.indexOf(opening);
        assertThat(at)
                .describedAs(
                        "there is no block opening with '%s' any more, so this guard is reading"
                                + " something that is not there",
                        opening.strip())
                .isNotNegative();
        int open = text.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return text.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the block opening with " + opening.strip() + " has no closing brace");
    }

    /**
     * Every switch there is, read off the record that declares them.
     *
     * <p>The component list and not the whole file: the record's own body holds methods with boolean
     * parameters of their own, and reading those as switches would demand a config line for each.
     */
    private static List<String> everySwitch() throws IOException {
        String code = codeOf(SETTINGS);
        int at = code.indexOf("public record CrossBoundary(");
        assertThat(at)
                .describedAs("the cross boundary switches are no longer a record called CrossBoundary, so"
                        + " this guard is reading a record that is not there")
                .isNotNegative();
        String components = code.substring(at, code.indexOf(')', at) + 1);
        List<String> found = new ArrayList<>();
        Matcher component = DECLARED.matcher(components);
        while (component.find()) {
            found.add(component.group(1));
        }
        assertThat(found)
                .describedAs("a reader that finds no switch would let every test below pass by having"
                        + " nothing to demand")
                .contains("pistons", "dispensers", "doors", "projectiles");
        return found;
    }

    /** The name a switch is written under in the file: the field, hyphenated. */
    private static String writtenName(String field) {
        return field.replaceAll("([A-Z])", "-$1").toLowerCase(Locale.ROOT);
    }

    @Test
    @DisplayName("every switch is read by the listener that is supposed to obey it")
    void everySwitchIsRead() throws IOException {
        String listener = codeOf(LISTENER).replaceAll("\\s+", "");
        List<String> deaf = new ArrayList<>();

        for (String field : everySwitch()) {
            if (!listener.contains("settings.get()." + field + "()")) {
                deaf.add(field);
            }
        }

        assertThat(deaf)
                .describedAs("a switch nothing reads is documented, is in the file, is turned off by an"
                        + " operator who needs it off, and changes nothing. There is no error and nothing"
                        + " in a log. This plugin shipped one for months")
                .isEmpty();
    }

    @Test
    @DisplayName("every switch has a line in the file an operator reads")
    void everySwitchIsWrittenDown() throws IOException {
        String block = blockOf(Files.readString(CONFIG, StandardCharsets.UTF_8), "cross-boundary {");
        List<String> hidden = new ArrayList<>();

        for (String field : everySwitch()) {
            if (!Pattern.compile("(?m)^\\s*" + writtenName(field) + "\\s*=")
                    .matcher(block)
                    .find()) {
                hidden.add(field);
            }
        }

        assertThat(hidden)
                .describedAs("a switch an operator cannot find is a switch they do not have")
                .isEmpty();
    }

    @Test
    @DisplayName("every line in the file is a switch we have")
    void everyLineIsASwitch() throws IOException {
        String block = blockOf(Files.readString(CONFIG, StandardCharsets.UTF_8), "cross-boundary {")
                .replaceAll("(?m)^\\s*#[^\\n]*", "");
        List<String> written = new ArrayList<>();
        Matcher line = WRITTEN.matcher(block);
        while (line.find()) {
            written.add(line.group(1));
        }
        List<String> ours = new ArrayList<>();
        for (String field : everySwitch()) {
            ours.add(writtenName(field));
        }

        assertThat(written)
                .describedAs("a line in the file that is not a switch is a setting an operator writes and"
                        + " nothing reads, which is the same lie arriving from the other side")
                .isNotEmpty()
                .allSatisfy(name -> assertThat(ours).contains(name));
    }

    @Test
    @DisplayName("the listener really refuses, so a clean pass is not a listener that reads and shrugs")
    void thelistenerReallyRefuses() throws IOException {
        String listener = codeOf(LISTENER);

        assertThat(listener.split("setCancelled\\(true\\)", -1).length - 1)
                .describedAs("if the cancels went, every test above would pass by the switches being read"
                        + " and nothing happening, which is the very defect they guard against")
                .isGreaterThanOrEqualTo(everySwitch().size() - 2);
    }
}
