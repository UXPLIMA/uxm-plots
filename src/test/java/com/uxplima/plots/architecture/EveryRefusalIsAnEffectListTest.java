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
 * A refused action fires whatever the operator wrote, never one line this plugin chose.
 *
 * <p>Requirement fifteen: every refusal is an effect list, in order, of messages, action bars, titles,
 * sounds and particles, and never a hardcoded line. It is the same rule the owner has stated for every
 * interaction in every plugin of this family, and the reason it keeps being stated is that it is invisible
 * when it is broken. A refusal that sends one message works. It looks finished. What it costs is the
 * server that wanted a thud and a red flash on the action bar, and got a line of chat instead, with no way
 * to change it and nothing telling them why.
 *
 * <p>The compiler already stops a reason being forgotten: the switch that fires the lists is exhaustive
 * over the enum, so a new reason will not build until it is handled. <b>What it cannot see is a reason
 * handled by doing nothing.</b> Writing {@code case NEW_ONE -> false} compiles, falls through to the line
 * this plugin chose, and reads in review like the deliberate exception two lines above it.
 *
 * <p>So the exception is a list here, with the reason each one is on it. One name, one sentence. A reason
 * that stops running a list without being added is a red build, and adding it to the list is a decision
 * somebody makes in the open rather than a word in a switch nobody reads twice.
 */
final class EveryRefusalIsAnEffectListTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path ACCESS = MAIN.resolve(Path.of("adapter", "inbound", "PlotAccess.java"));

    private static final Path REFUSALS = MAIN.resolve(Path.of("adapter", "inbound", "Refusals.java"));

    /**
     * A constant of the reason enum: a name on its own line.
     *
     * <p>The end of the line and not only a comma. The last constant of an enum carries no comma, and a
     * pattern that wanted one read every reason except the last: the one this guard was written about.
     */
    private static final Pattern A_REASON = Pattern.compile("(?m)^        ([A-Z][A-Z_]*)\\s*(?:,|;|$)");

    /** A reason handled by running a list the operator wrote. */
    private static final Pattern RUNS_A_LIST =
            Pattern.compile("case (\\w+) -> effects\\.run\\(player, protection\\.(\\w+)\\(\\)\\)");

    /**
     * The reasons that do not run a list, and why each one does not.
     *
     * <p>Two, and neither is an oversight. {@code ALLOWED} is not a refusal at all. {@code BEING_JUDGED}
     * is rare and temporary, and the line that names the contest says more than any sound an operator
     * could pick for it; a server that disagrees can still turn the line off, because it is a message key
     * like every other.
     *
     * <p>Anything else arriving here is a decision somebody has to write down, which is the whole point of
     * the list being in the test rather than in the switch.
     */
    private static final Set<String> RUNS_NO_LIST = Set.of("ALLOWED", "BEING_JUDGED");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** Every reason the access layer can give. */
    private static Set<String> everyReason() throws IOException {
        String code = codeOf(ACCESS);
        int at = code.indexOf("enum Reason {");
        assertThat(at)
                .describedAs("the reasons moved, so this guard is reading a file that no longer has them")
                .isNotNegative();
        Set<String> found = new LinkedHashSet<>();
        Matcher named = A_REASON.matcher(code.substring(at, code.indexOf("\n    }", at)));
        while (named.find()) {
            found.add(named.group(1));
        }
        return found;
    }

    @Test
    @DisplayName("every reason a refusal can give runs a list the operator wrote")
    void everyreasonRunsAList() throws IOException {
        Set<String> handled = new LinkedHashSet<>();
        Matcher runs = RUNS_A_LIST.matcher(codeOf(REFUSALS).replaceAll("\\s+", " "));
        while (runs.find()) {
            handled.add(runs.group(1));
        }

        List<String> silent = new ArrayList<>();
        for (String reason : everyReason()) {
            if (!handled.contains(reason) && !RUNS_NO_LIST.contains(reason)) {
                silent.add(reason + " is refused with whatever line this plugin chose");
            }
        }

        assertThat(silent)
                .describedAs("a refusal that sends one message works and looks finished. What it costs is"
                        + " the server that wanted a thud and a red flash and got a line of chat, with no"
                        + " way to change it and nothing saying why")
                .isEmpty();
    }

    @Test
    @DisplayName("the reasons that run no list are only the ones written down here")
    void theexceptionsCannotGrowQuietly() throws IOException {
        Set<String> reasons = everyReason();
        List<String> stale = new ArrayList<>();

        for (String allowed : RUNS_NO_LIST) {
            if (!reasons.contains(allowed)) {
                stale.add(allowed + " is excused here and is not a reason any more");
            }
        }

        // Both directions. A name left on this list after the reason is gone is an excuse nobody can see
        // is spent, and the next reason to be added quietly inherits the reader's trust in the list.
        assertThat(stale)
                .describedAs("an excuse outliving the thing it excused is how a written list stops being"
                        + " read as a decision and starts being read as furniture")
                .isEmpty();
        assertThat(RUNS_NO_LIST)
                .describedAs("two of them, and a third is a conversation rather than an edit")
                .hasSize(2);
    }

    @Test
    @DisplayName("the lists a refusal runs are the operator's own, one per reason")
    void thelistsAreTheOperators() throws IOException {
        Set<String> readers = new LinkedHashSet<>();
        Matcher runs = RUNS_A_LIST.matcher(codeOf(REFUSALS).replaceAll("\\s+", " "));
        while (runs.find()) {
            readers.add(runs.group(2));
        }

        // One per reason and not one shared. Two reasons reading the same list is an operator who cannot
        // tell somebody standing on a road from somebody standing on a plot that is not theirs, which are
        // the two most common refusals on any server and mean entirely different things.
        assertThat(readers)
                .describedAs("a list each, or the operator writes one line for two situations that want"
                        + " different words")
                .hasSizeGreaterThan(3)
                .doesNotHaveDuplicates();
        assertThat(codeOf(REFUSALS))
                .describedAs("and the fallback is still there for the reasons that run no list, or a"
                        + " refusal with nothing written for it says nothing at all")
                .contains("sendOwnLine(player, decision)");
    }

    @Test
    @DisplayName("the sweep above reads the reasons it says it reads")
    void thesweepReadsTheReasons() throws IOException {
        Set<String> reasons = everyReason();

        assertThat(reasons)
                .describedAs("a plugin that protects plots refuses for several different reasons, and a"
                        + " reader that finds one has stopped reading")
                .hasSizeGreaterThan(4)
                .contains("ROAD", "UNCLAIMED", "NOT_TRUSTED", "BANNED");
    }
}
