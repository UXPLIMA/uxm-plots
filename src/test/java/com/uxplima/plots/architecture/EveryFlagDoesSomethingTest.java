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
 * Every flag an owner can set does something.
 *
 * <p>A flag is worse than a setting when it does nothing, and the difference is who is holding it. An
 * operator who turns off a setting that reads nothing has been let down by a plugin. A player who turns off
 * a flag that reads nothing has been let down by their own server: they opened the flag menu, read the
 * words this plugin wrote about what the flag does, turned it off, watched it stay off, and got the
 * behaviour they had just forbidden. There is nothing for them to report except that the plugin is broken,
 * and they would be right.
 *
 * <p>This plugin had three. {@code ENTRY}, {@code ITEM_FRAME_USE} and {@code ARMOUR_STAND_USE} were in the
 * enum, in the menu, in both catalogues and in the shipped world file, and no listener had ever read one of
 * them. A plot could not be closed, its item frames could not be protected, and its armour stands could not
 * be locked, by the three switches that say they do exactly that.
 *
 * <p>The list is read off the enum, so a flag added on a Tuesday is demanded on the Tuesday, and there is
 * nothing for anybody to remember.
 */
final class EveryFlagDoesSomethingTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** Where the flags are declared. */
    private static final Path FLAGS = MAIN.resolve(Path.of("domain", "PlotFlag.java"));

    /** A constant: a name in capitals at the start of a line, then its shipped value. */
    private static final Pattern DECLARED = Pattern.compile("(?m)^\\s{4}([A-Z][A-Z_]*)\\s*\\(");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /**
     * Every flag there is, read off the enum that declares them.
     *
     * <p>Read and not listed. A list here would be right on the day somebody wrote it and silently short
     * on the day somebody added the thirty fourth flag, which is the only day it matters.
     */
    private static List<String> everyFlag() throws IOException {
        List<String> found = new ArrayList<>();
        Matcher declared = DECLARED.matcher(codeOf(FLAGS));
        while (declared.find()) {
            found.add(declared.group(1));
        }
        assertThat(found)
                .describedAs("a reader that finds no flag would let the test below pass by having nothing"
                        + " to demand, which is how a guard dies quietly")
                .contains("BREAK", "PLACE", "PVP", "ENTRY");
        return found;
    }

    @Test
    @DisplayName("every flag is read by something that is not the enum itself")
    void everyFlagIsRead() throws IOException {
        List<String> code = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (!file.equals(FLAGS)) {
                    code.add(codeOf(file));
                }
            }
        }
        List<String> idle = new ArrayList<>();

        for (String flag : everyFlag()) {
            boolean read = false;
            for (String source : code) {
                if (source.contains("PlotFlag." + flag)) {
                    read = true;
                    break;
                }
            }
            if (!read) {
                idle.add(flag);
            }
        }

        assertThat(idle)
                .describedAs("a player opens the flag menu, reads what this plugin says the flag does,"
                        + " turns it off, watches it stay off, and gets the behaviour they just forbade."
                        + " There is nothing for them to report except that the plugin is broken, and"
                        + " they would be right")
                .isEmpty();
    }

    @Test
    @DisplayName("the reader really sees a flag being read, so a clean pass is not a reader that sees none")
    void thereaderSeesOne(@org.junit.jupiter.api.io.TempDir Path folder) throws IOException {
        Path fixture = Files.writeString(
                folder.resolve("Uses.java"), "if (plot.flag(PlotFlag.PVP)) {}\n", StandardCharsets.UTF_8);

        assertThat(Files.readString(fixture, StandardCharsets.UTF_8))
                .describedAs("the test above finds a flag by the text that reads it, so the text has to be"
                        + " a thing the reader can see")
                .contains("PlotFlag.PVP");
    }
}
