package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.uxplima.uxmlib.condition.action.ActionContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every seam the action engine offers, wired to this server.
 *
 * <p>An effect list is the operator's own words, and a seam nobody wired is the way those words stop
 * happening. It has two faces and neither is diagnosable from the file. The older library discards the
 * line: the file is right, the log is clean, and the command never runs. The newer one throws and names
 * the seam, which is louder and still costs every line the operator wrote after it.
 *
 * <p>This plugin wired three of eight. {@code [console]} in a contest's fanfare did nothing, so did
 * {@code [player]}, a broadcast rendered to an audience with no members, {@code [bossbar]} asked for a
 * delay that was not there, and {@code [take-money]} read every balance as zero on a server with a
 * working economy.
 *
 * <p><b>The guard reads the library rather than a list written here.</b> The seams are the builder's own
 * methods, found by reflection, so the day the engine grows a ninth one this goes red and asks for it
 * instead of the plugin quietly offering eight of nine for a year. A list in a test is a list somebody
 * has to remember to update, and nobody does: that is how three of eight happened.
 *
 * <p>What it cannot check is that a seam is wired to the right thing, and that is the one thing left to
 * read by eye. A {@code playerSink} pointed at the console would pass here and would run every operator's
 * player command as the server.
 *
 * <p>It reads one file, so the last case holds that one file is all there is. A second place that built a
 * context would be wired by whoever wrote it and forgotten by this, which is the same defect one level up:
 * a context built for no player takes an audience with no members, and its messages render and are
 * dropped. The menu engine's own {@code MenuActionContext} is not one of these: the library builds it.
 */
final class EverySeamTheEffectEngineOffersIsWiredTest {

    private static final Path RUNNER =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "outbound", "Effects.java");

    /** Every seam the builder offers: a public method of its own that hands the builder back. */
    private static List<String> seams() {
        List<String> found = new ArrayList<>();
        for (Method method : ActionContext.Builder.class.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())
                    && !method.isSynthetic()
                    && method.getReturnType() == ActionContext.Builder.class) {
                found.add(method.getName());
            }
        }
        return List.copyOf(found);
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("the engine offers seams, and the reflection that finds them finds some")
    void theseamsAreFound() {
        assertThat(seams())
                .describedAs("a reflection that finds no seam is a broken reflection, and it would make"
                        + " the case below pass on an empty list")
                .hasSizeGreaterThanOrEqualTo(6)
                .contains("consoleSink", "playerSink", "broadcast", "later");
    }

    @Test
    @DisplayName("every one of them is wired where this plugin builds a context")
    void everyseamIsWired() throws IOException {
        String runner = codeOf(RUNNER);
        List<String> unwired = new ArrayList<>();

        for (String seam : seams()) {
            if (!runner.contains("." + seam + "(")) {
                unwired.add(seam);
            }
        }

        assertThat(unwired)
                .describedAs("a seam nobody wired is a verb an operator wrote that does not happen. The"
                        + " older library discards it silently and the newer one throws and loses the rest"
                        + " of the list, and neither is something the operator can see in a file that"
                        + " reads correctly. Wire it, or wire it to the library's own explicit nothing"
                        + " (CommandSink.noop, Audience.empty) so that the choice is written down.")
                .isEmpty();
    }

    @Test
    @DisplayName("one file builds a context and one file runs a list, and it is the same file")
    void onlyoneFileRunsAList() throws IOException {
        List<String> builders = new ArrayList<>();
        List<String> runners = new ArrayList<>();

        try (Stream<Path> files = Files.walk(Path.of("src", "main", "java"))) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = codeOf(file).replaceAll("\\s+", "");
                if (code.contains("ActionContext.builder(")) {
                    builders.add(file.getFileName().toString());
                }
                if (code.contains("ActionList.parse(")) {
                    runners.add(file.getFileName().toString());
                }
            }
        }

        assertThat(builders)
                .describedAs("a second place that builds a context is wired by whoever wrote it and"
                        + " forgotten by this guard. Run the list through Effects, or add the file here"
                        + " and say why it is its own.")
                .containsExactly(RUNNER.getFileName().toString());
        assertThat(runners)
                .describedAs("a second place that runs a list answers a refused cost its own way. This"
                        + " one tells the two apart: a line the engine cannot read is a fault and goes to"
                        + " the console, a cost nobody can pay is the operator's gate working and does"
                        + " not. A copy of that decision is the copy that keeps the old answer.")
                .containsExactly(RUNNER.getFileName().toString());
    }

    @Test
    @DisplayName("nothing silences a seam without saying so, because silence is what this guard is about")
    void nothingIsSilencedQuietly() throws IOException {
        String runner = codeOf(RUNNER);

        // The library offers an explicit nothing for two of the seams, and it is a legitimate answer. It
        // is not one this plugin has a use for: every list here runs for a player on a running server. If
        // one ever arrives, it belongs beside a comment saying which list means it, and this case is what
        // makes somebody write that comment.
        assertThat(runner)
                .describedAs("CommandSink.noop() discards a command the operator wrote. If that is really"
                        + " what a list here means, say so in a comment and change this case.")
                .doesNotContain("CommandSink.noop()");
        assertThat(runner)
                .describedAs("Audience.empty() renders a broadcast and drops it, which is the exact"
                        + " failure this guard exists for")
                .doesNotContain("Audience.empty()");
    }
}
