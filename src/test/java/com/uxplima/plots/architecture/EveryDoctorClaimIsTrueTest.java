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
 * A method that says the doctor reports it is one the doctor reports.
 *
 * <p>{@code EveryDoctorAsksWhatThisPluginHasTest} holds the other direction: the checks a plugin of this
 * shape has to offer are here and are wired. It cannot see this one. A method can say in its own javadoc
 * that somebody reads it and be read by nobody, and the sentence is what makes it invisible: the next
 * person to look at the method reads the claim, believes it, and moves on.
 *
 * <p>There were forty eight claims when this was written and <b>four of them were false</b>. Two were a
 * fortnight old and two were written in the slices just before this one, by somebody who typed "which the
 * doctor reports" while writing the method and never went back to make it so. That is the shape: the
 * sentence is written at the moment the method is, and the wiring is a second job at the other end of the
 * composition root.
 *
 * <p>What the four hid is worth listing, because none of them is a number for its own sake. A set of plots
 * waiting to be photographed that grows and is never drained. A contest lock a member of staff lifted and
 * forgot. A roster that outlived the players in it. And the mark that says this server is still hearing
 * from the rest of the estate, which is <b>the only sign of life a silent network has</b>: every plot still
 * works, every command still answers, and the one symptom is a plot claimed on one server being claimable
 * again on another an hour later.
 *
 * <p>The claim is read off the javadoc rather than listed here. A method that gains the sentence tomorrow
 * is checked tomorrow, and one that loses it stops being checked, which is the right way round: the
 * sentence is the promise.
 */
final class EveryDoctorClaimIsTrueTest {

    private static final Path SOURCE = Path.of("src", "main", "java");

    private static final Path ROOT =
            SOURCE.resolve(Path.of("com", "uxplima", "plots", "bootstrap", "PluginModule.java"));

    /** A javadoc that names the doctor, and the public method directly under it. */
    private static final Pattern CLAIMED = Pattern.compile(
            "/\\*\\*(?:(?!\\*/).)*?doctor reports(?:(?!\\*/).)*?\\*/\\s*(?:@\\w+\\s*)*public\\s+[\\w.<>,\\[\\]\\s]+?\\s+(\\w+)\\s*\\(",
            Pattern.DOTALL);

    @Test
    @DisplayName("every method that says the doctor reports it is one the composition root hands over")
    void everyClaimIsWired() throws IOException {
        String root = Files.readString(ROOT, StandardCharsets.UTF_8);
        List<String> claimed = new ArrayList<>();
        List<String> unwired = new ArrayList<>();

        try (Stream<Path> files = Files.walk(SOURCE)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                Matcher claim = CLAIMED.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (claim.find()) {
                    String name = claim.group(1);
                    claimed.add(name);
                    if (!root.contains("::" + name) && !root.contains("." + name + "(")) {
                        unwired.add(file.getFileName() + ": " + name);
                    }
                }
            }
        }

        assertThat(claimed)
                .describedAs("a reader that finds no claim would pass by having nothing to check, which"
                        + " is how a guard dies quietly")
                .hasSizeGreaterThan(20);
        assertThat(unwired)
                .describedAs("the sentence is what makes this invisible. The next person to look at the"
                        + " method reads the claim, believes it, and moves on. Four of the forty eight"
                        + " were false when this was written, and two of those were a fortnight old")
                .isEmpty();
    }

    @Test
    @DisplayName("the doctor really answers, so a clean pass is not a list of checks nobody runs")
    void thedoctorReallyAnswers() throws IOException {
        String root = Files.readString(ROOT, StandardCharsets.UTF_8);

        assertThat(root)
                .describedAs("if the list stopped being handed over, every claim above would still be"
                        + " true of a doctor that says nothing")
                .contains("PluginHealth.whatIsHeld(")
                .contains("PluginHealth.estate(");
        assertThat(Files.readString(
                        SOURCE.resolve(Path.of("com", "uxplima", "plots", "adapter", "outbound", "PluginHealth.java")),
                        StandardCharsets.UTF_8))
                .describedAs(
                        "and the checks themselves have to read their suppliers rather than answer" + " a fixed line")
                .contains("waitingToBePhotographed.get()")
                .contains("lastSeen.get()");
    }
}
