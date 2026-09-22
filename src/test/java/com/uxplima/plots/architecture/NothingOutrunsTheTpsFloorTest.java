package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Generating ahead asks the floor before every batch, and there is no way past it.
 *
 * <p>Generating a chunk is the most expensive thing a server does. A world generating ahead is a server
 * doing the expensive thing while people are playing on it, and one that does not stop is one that empties
 * a server. The operator's report is never "the pre-generator I turned on three weeks ago is still
 * running". It is "your plugin lags", and by then they have already written the review.
 *
 * <p><b>There is no fast mode.</b> Every plugin in this market ships a switch whose own documentation says
 * it may corrupt a world, and every one of them has a support thread full of people who turned it on. The
 * brief says, in those words, that a switch like that is not one we ship. This fence is what keeps that
 * true after the first operator asks for it, because the ask is always reasonable and the answer is always
 * no.
 *
 * <p>The floor cannot be written away either. A floor of zero is the fast mode under another name, so the
 * plan refuses to hold one: an operator who wants to generate faster widens the batch, which costs time on
 * the server and never costs data.
 *
 * <p>Requirement four: generating ahead runs in the background and stops at a floor the operator sets.
 */
final class NothingOutrunsTheTpsFloorTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The one class that decides whether a batch happens. */
    private static final Path DRIVER = MAIN.resolve(Path.of("application", "GenerateAhead.java"));

    /** The record that holds what an operator asked for, and refuses to hold an unsafe answer. */
    private static final Path PLAN = MAIN.resolve(Path.of("domain", "world", "PregenPlan.java"));

    /** What the shipped world file offers an operator. */
    private static final Path WORLD = Path.of("src", "main", "resources", "worlds", "creative.conf");

    /**
     * The vocabulary of a fast mode.
     *
     * <p>Named by the words rather than by a mechanism, because the mechanism is whatever the next person
     * reaches for and the word is what the request arrives as. Somebody adding one of these has decided
     * something this plugin decided against, and they should have to read this file to do it.
     */
    private static final List<String> FAST_MODE =
            List.of("fastmode", "fast-mode", "unsafe", "turbo", "aggressive", "ignoretps", "notpslimit", "nolimit");

    /** Ways of reaching a chunk that wait for it, which is the one thing this job must never do. */
    private static final List<String> BLOCKING =
            List.of("getChunkAt(", "loadChunk(", "setForceLoaded", ".join()", ".get()");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /**
     * One method's body, cut out by counting braces.
     *
     * <p>An ordering assertion reads one method body, always, and never a file. Two calls in two different
     * methods are in whatever order somebody declared the methods in, which is not an order anything runs
     * in. This repository has shipped that mistake twice: see
     * {@code docs/notes/2026-09-22-a-formatter-can-pass-a-guard.md}.
     */
    private static String bodyOf(String code, String signature) {
        String tight = code.replaceAll("\\s+", "");
        int at = tight.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "the guard is looking for '%s' and it is not there any more, so it guards"
                                + " nothing. Point it at the method this was renamed to",
                        signature)
                .isNotNegative();
        int open = tight.indexOf('{', at + signature.length());
        int depth = 0;
        for (int index = open; index < tight.length(); index++) {
            char character = tight.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return tight.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    @Test
    @DisplayName("the floor is asked before a batch is, and the answer stops the pass")
    void thefloorComesFirst() throws IOException {
        String body = bodyOf(codeOf(DRIVER), "publicvoidtick(");

        int asked = body.indexOf("plan.tpsFloor()");
        int worked = body.indexOf("batch(world,");

        assertThat(asked)
                .describedAs("a pass that never asks is a pre-generator that runs through a server's worst"
                        + " minute, which is the minute it makes worse")
                .isNotNegative();
        assertThat(worked).isNotNegative();
        assertThat(asked)
                .describedAs("asking after working is asking about a chunk that has already been" + " requested")
                .isLessThan(worked);
        assertThat(body.substring(asked, worked))
                .describedAs("and the answer has to stop the pass. A version that asks, notes it and goes"
                        + " ahead anyway is what somebody writes while keeping the diagnostics and taking"
                        + " out a rule they think is in the way")
                .contains("continue;");
    }

    @Test
    @DisplayName("one place asks for a chunk, so there is no batch that skipped the floor")
    void oneplaceAsksForAChunk() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(DRIVER)) {
                    continue;
                }
                if (codeOf(file).contains("chunks.generate(")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs(
                        "a second caller is a second batch, and it would be the one that never asked" + " the floor")
                .isEmpty();
    }

    @Test
    @DisplayName("there is no fast mode, in the code or in the file an operator reads")
    void thereIsNoFastMode() throws IOException {
        List<String> found = new ArrayList<>();
        String driver = codeOf(DRIVER).toLowerCase(Locale.ROOT).replace(" ", "");
        String offered = Files.readString(WORLD, StandardCharsets.UTF_8)
                .toLowerCase(Locale.ROOT)
                .replaceAll("(?m)^\\s*#[^\\n]*", "");

        for (String word : FAST_MODE) {
            if (driver.contains(word)) {
                found.add("the driver names " + word);
            }
            if (offered.contains(word)) {
                found.add("the world file offers " + word);
            }
        }
        for (String waiting : BLOCKING) {
            if (codeOf(DRIVER).contains(waiting)) {
                found.add("the driver waits on a chunk: " + waiting);
            }
        }

        assertThat(found)
                .describedAs("a switch whose documentation says it can corrupt data is not a switch we"
                        + " ship, and the request for one always arrives as a reasonable question")
                .isEmpty();
    }

    @Test
    @DisplayName("the floor cannot be written away, because a floor of zero is a fast mode with a new name")
    void thefloorCannotBeWrittenAway() throws IOException {
        String plan = codeOf(PLAN);

        assertThat(plan)
                .describedAs("without this an operator reaches the switch we did not ship by writing a"
                        + " number, and nothing anywhere says what they have done")
                .contains("LOWEST_FLOOR")
                .contains("Math.max(LOWEST_FLOOR, tpsFloor)");
        assertThat(codeOf(DRIVER))
                .describedAs("and the driver really does batch and really does mark, so a clean pass is"
                        + " not a pre-generator that generates nothing")
                .contains("chunks.generate(")
                .contains("marks.remember(");
    }
}
