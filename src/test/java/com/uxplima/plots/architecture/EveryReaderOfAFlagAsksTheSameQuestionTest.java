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
 * Everything that reads a flag reads it the same way, including the part a level can change.
 *
 * <p>Requirement fourteen: a world sets the defaults, a plot overrides them, and a world may lock a flag so
 * that no plot may change it. Requirement seventy five: a level may unlock one. <b>The two meet in one
 * method and only the first was written there.</b>
 *
 * <p>{@code SetFlag} asked whether the plot's level had earned the unlock, allowed the write, saved it and
 * told the owner it was done. The resolution answered with the world's value regardless, because it did
 * not know levels existed. So the flag was stored, drawn as set on the panel, reported as set in the chat,
 * and did nothing: the protection layer, the chat channel, the entry rule and the hologram all ask the
 * same method.
 *
 * <p><b>Nothing failed. Nothing logged.</b> An operator who sold a level that unlocks a flag sold a
 * setting that reads as on and behaves as off, and the only way to find it is to stand on the plot and try
 * the thing the flag is about.
 *
 * <p>The signature is the fix. There is no overload that leaves the question out, so a reader cannot
 * forget to ask it; six places read a flag and a seventh will be written. A reader that quietly disagreed
 * with the one that wrote the value is the whole failure, and the compiler is the only thing that can hold
 * a rule spread over six files.
 */
final class EveryReaderOfAFlagAsksTheSameQuestionTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path RESOLUTION = MAIN.resolve(Path.of("domain", "PlotFlags.java"));

    private static final Path SETTING = MAIN.resolve(Path.of("application", "SetFlag.java"));

    /** Where a call to the resolution begins. What it was handed is counted out by brackets, not matched. */
    private static final Pattern READS = Pattern.compile("PlotFlags\\.valueOf\\(");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** From an opening bracket to the one that closes it, so a nested call is not mistaken for the end. */
    private static String argumentsFrom(String code, int open) {
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '(') {
                depth++;
            } else if (character == ')') {
                depth--;
                if (depth == 0) {
                    return code.substring(open + 1, index);
                }
            }
        }
        throw new IllegalStateException("a call beginning at " + open + " is never closed");
    }

    /** Every place in this plugin that asks what a flag is. */
    private static List<String> everyReader() throws IOException {
        List<String> found = new ArrayList<>();
        try (Stream<Path> walking = Files.walk(MAIN)) {
            for (Path file : walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                if (file.equals(RESOLUTION)) {
                    continue;
                }
                String code = codeOf(file).replaceAll("\\s+", " ");
                Matcher reads = READS.matcher(code);
                while (reads.find()) {
                    // Counted out rather than matched. The arguments hold calls of their own, and a
                    // pattern that stopped at the first closing bracket read the first argument and
                    // called the rest missing: this guard's own first draft reported every reader.
                    found.add(file.getFileName() + ": " + argumentsFrom(code, reads.end() - 1));
                }
            }
        }
        return found;
    }

    @Test
    @DisplayName("the resolution asks whether a level opened the lock")
    void theresolutionAsks() throws IOException {
        String code = codeOf(RESOLUTION).replaceAll("\\s+", " ");

        assertThat(code)
                .describedAs("without this a plot that earned the unlock has the flag written, shown as"
                        + " set, and ignored by everything that reads it")
                .contains("world.isLocked(flag) && !plot.map(held -> unlockedByLevel.test(held.id(), flag))");
        assertThat(code)
                .describedAs("and there is no overload that leaves the question out, or the next reader"
                        + " takes the one that does not ask")
                .doesNotContain("valueOf(PlotFlag flag, Optional<Plot> plot, PlotWorldSpec world) {");
    }

    @Test
    @DisplayName("every reader hands the resolution an answer of its own")
    void everyreaderAnswers() throws IOException {
        List<String> deaf = new ArrayList<>();

        for (String reader : everyReader()) {
            if (!reader.contains("unlockedByLevel") && !reader.contains("UnlocksTheFlag")) {
                deaf.add(reader);
            }
        }

        assertThat(deaf)
                .describedAs("a reader that answered no for everybody would be a reader quietly"
                        + " disagreeing with the one that wrote the value")
                .isEmpty();
    }

    @Test
    @DisplayName("the write and the read ask the same thing")
    void thewriteAndTheReadAgree() throws IOException {
        String setting = codeOf(SETTING).replaceAll("\\s+", " ");

        // The two halves of one rule, in two files, and nothing but this test reads them together. A
        // write that asked one question and a read that asked another is exactly what was here.
        assertThat(setting)
                .describedAs("the write asks whether the level unlocked it for this plot")
                .contains("world.isLocked(flag) && !unlockedByLevel.test(id, flag)");
        assertThat(codeOf(RESOLUTION))
                .describedAs("and the read asks the same question of the same thing, which is the plot"
                        + " rather than the person standing on it: the right belongs to the build")
                .contains("unlockedByLevel.test(held.id(), flag)");
    }

    @Test
    @DisplayName("the sweep above finds the readers it says it reads")
    void thesweepFindsTheReaders() throws IOException {
        List<String> readers = everyReader();

        // Without this the guard above passes by finding nothing, which a rename of the resolution would
        // do to it quietly.
        assertThat(readers)
                .describedAs("a protection layer, a chat channel, an entry rule, a panel tile and two"
                        + " replies all ask what a flag is")
                .hasSizeGreaterThan(4);
    }
}
