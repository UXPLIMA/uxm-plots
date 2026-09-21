package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The bar is read from the clock every time it is drawn, and there is one of it per language rather than
 * per player.
 *
 * <p>Two rules, and each of them has an obvious wrong way to write it that works on the machine it was
 * written on.
 *
 * <p>A countdown is the thing everybody writes as a number that goes down. It is wrong after a restart,
 * wrong after a lag spike, wrong on a server whose tick loop runs slowly, and wrong in a way nobody can see
 * without watching a bar for an hour next to a clock. Read from the clock it is right in all three cases
 * without knowing about any of them, and it is the same rule that lets a contest survive a restart with
 * nothing to catch up. This plugin stores nothing it can work out, and a bar is the place where storing it
 * looks cheapest.
 *
 * <p>A boss bar carries one name for everybody who sees it. One bar for the server would be the countdown
 * written in whichever language the file was read in, which is the failure this plugin has already shipped
 * once through a different door. One bar per player is right and costs an object per player per contest,
 * which on a full server with four contests is two thousand of them. Per language is the smallest thing
 * that is still right.
 */
final class TheContestBarIsReadFromTheClockTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path BAR = MAIN.resolve(Path.of("adapter", "inbound", "ContestBossBar.java"));

    private static final Path SCHEDULE = MAIN.resolve(Path.of("domain", "contest", "ContestSchedule.java"));

    /**
     * A field declaration: a private something with a name and no bracket after it.
     *
     * <p>A regex rather than a word search, because {@code private long runsBefore(...)} is a method and a
     * guard that read it as a field would fail on code that is exactly right.
     *
     * <p>It matches any type rather than a list of number types. The first draft of this guard looked for
     * {@code private long} and {@code private float}, and passed a break that held the countdown in a
     * {@code Map<String, Float>}, one entry per bar, which is how somebody would actually write it. A guard
     * that names the wrong ways has to name all of them, so this one names the right ones instead.
     */
    private static final java.util.regex.Pattern FIELD =
            java.util.regex.Pattern.compile("private (?:final )?[\\w.<>,?\\[\\] ]+? (\\w+)\\s*[;=]");

    /** What the bar is allowed to hold: its collaborators, and the bars themselves. */
    private static final java.util.Set<String> MAY_BE_HELD =
            java.util.Set.of("server", "messages", "entries", "contests", "isAPlotWorld", "settings", "clock", "bars");

    private static java.util.List<String> fieldsOf(Path file, java.util.Set<String> allowed) throws IOException {
        return FIELD.matcher(codeOf(file))
                .results()
                .map(found -> found.group(1))
                .filter(name -> !allowed.contains(name))
                .toList();
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("the bar's progress comes off the schedule and the clock")
    void theprogressIsRead() throws IOException {
        String packed = codeOf(BAR).replaceAll("\\s+", "");

        assertThat(packed)
                .describedAs("worked out on every pass, so a lag spike, a restart and a slow tick loop all"
                        + " leave the bar exactly where the clock says it should be")
                .contains("bar.progress((float)contest.schedule().phaseLeftFractionAt(now))");
    }

    @Test
    @DisplayName("nothing about the countdown is held between passes")
    void nothingIsHeld() throws IOException {
        String code = codeOf(BAR);

        assertThat(code)
                .describedAs("nothing counts anything down")
                .doesNotContain("AtomicLong")
                .doesNotContain("-=")
                .doesNotContain("--;");
        assertThat(fieldsOf(BAR, MAY_BE_HELD))
                .describedAs("the bars themselves are held, because rebuilding a boss bar every second"
                        + " would make it flicker. Anything else held beside them is the countdown, whatever"
                        + " it is called and whatever it is wrapped in, and the countdown is the one thing"
                        + " that must not be held.")
                .isEmpty();
    }

    @Test
    @DisplayName("the fraction itself never counts down either")
    void thefractionIsRead() throws IOException {
        String code = codeOf(SCHEDULE);

        assertThat(fieldsOf(SCHEDULE, java.util.Set.of()))
                .describedAs("the schedule is a record of four written times and holds no state at all."
                        + " A field added to it would be the same defect one layer down.")
                .isEmpty();
        assertThat(code)
                .describedAs("the fraction is the phase's own remainder over the phase's own length")
                .contains("phaseLeftAt(now).toMillis() / span.toMillis()");
    }

    @Test
    @DisplayName("there is one bar per language and not one for the server")
    void onePerLanguage() throws IOException {
        String packed = codeOf(BAR).replaceAll("\\s+", "");

        assertThat(packed)
                .describedAs("a single bar carries one name for everybody, so it would be the countdown"
                        + " written in whichever language the file happened to be read in")
                .contains("messages.localeOf(watching).toLanguageTag()");
        assertThat(codeOf(BAR))
                .describedAs("the name is rendered for the player looking at it")
                .contains("messages.render(");
    }

    @Test
    @DisplayName("a bar nobody is owed is hidden before it is let go of")
    void hiddenBeforeDropped() throws IOException {
        assertThat(codeOf(BAR).replaceAll("\\s+", ""))
                .describedAs("a bar let go of without being hidden stays on the screen of whoever was"
                        + " looking at it until they reconnect, which on a reload is everybody")
                .contains("hide(held.getValue());")
                .contains("bars.values().forEach(this::hide);");
    }
}
