package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A rent that runs out takes away a right to build and does nothing else, ever.
 *
 * <p>This is the requirement in the brief, written out: "rent that lapses freezes building and never
 * destroys the build". It is also the thing every competitor in this market gets wrong, and the way they
 * get it wrong is always the same. Somebody writes a sweep that finds the expired tenancies, and then
 * somebody asks what happens to the plot, and the honest answer of "nothing" feels unfinished next to a
 * method that is already looping over them. So the sweep resets the plot, and a year later a server runs it
 * against a clock that was wrong for an hour and a hundred builds are gone.
 *
 * <p>There is no sweep here, and that is the defence. Whether a tenancy runs is {@code until} against the
 * clock, asked when somebody tries to place a block. There is no loop to add a reset to.
 *
 * <p>The second half is ownership. Nothing about a rent moves a plot, so when the time runs out there is
 * nothing to move back: the owner has had it all along and the tenant has had a permission. A design where
 * the plot changes hands for the period is one where every failure to change it back is somebody losing
 * their plot.
 *
 * <p>Requirement seventy, last clause: rent that lapses freezes building and never destroys the build.
 */
final class ALapsedRentDestroysNothingTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path RENTING = MAIN.resolve(Path.of("application", "RentPlot.java"));

    private static final Path TENANCY = MAIN.resolve(Path.of("domain", "sale", "Tenancy.java"));

    private static final Path STORE = MAIN.resolve(Path.of("adapter", "outbound", "store", "SqlRentRepository.java"));

    private static final Path MIGRATION = Path.of("src", "main", "resources", "db", "migration", "V17__rent.sql");

    /** What destroying looks like. Any of it in the rent path is somebody's month of work. */
    private static final List<String> DESTROYS =
            List.of("forget(", "reset(", "clear(", "plots.delete(", "ownedBy(", "snapshot");

    /**
     * A migration with its comments taken out.
     *
     * <p>Read without them because the comments are where the rule is written down, and a guard that read
     * them would fail on a file that explains itself. It did.
     */
    private static String columnsOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*--[^\\n]*$", "");
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("the rent path destroys nothing and moves no plot")
    void thernetPathDestroysNothing() throws IOException {
        String code = codeOf(RENTING);
        List<String> found = new ArrayList<>();

        for (String destroying : DESTROYS) {
            if (code.contains(destroying)) {
                found.add(destroying);
            }
        }

        assertThat(found)
                .describedAs("a rent that reset a plot when it lapsed would be a server running it against"
                        + " a clock that was wrong for an hour and a hundred builds gone")
                .isEmpty();
    }

    @Test
    @DisplayName("whether a tenancy runs is a comparison against the clock")
    void itisworkedOut() throws IOException {
        assertThat(codeOf(TENANCY))
                .describedAs("a stored state is wrong every time the server is down over the moment it"
                        + " should have changed")
                .contains("return now.isBefore(until)");
        assertThat(columnsOf(MIGRATION))
                .describedAs("and there is no column for it one row down, where it would be just as"
                        + " invisible and just as wrong")
                .doesNotContain("lapsed")
                .doesNotContain("expired")
                .doesNotContain("active");
    }

    /** Where the timers are, which is the only place in this plugin that starts one. */
    private static final Path ROOT = MAIN.resolve(Path.of("bootstrap", "PluginModule.java"));

    @Test
    @DisplayName("nothing anywhere sweeps the tenancies")
    void nosweep() throws IOException {
        // Looked for in two places, because a sweep is written in two: the loop lives in the use case and
        // the timer that calls it lives in the composition root. A guard that wanted both in one file
        // would pass a sweep written the way sweeps are actually written. It did.
        assertThat(codeOf(RENTING))
                .describedAs("a loop over the tenancies is a loop somebody will eventually be asked to also"
                        + " tidy the plot up in, and the honest answer of doing nothing feels unfinished"
                        + " next to a method that is already looping")
                .doesNotContain("sweep");

        List<String> timers = new ArrayList<>();
        for (String started : codeOf(ROOT).split("Timer\\(", -1)) {
            if (started.length() > 0
                    && started.substring(0, Math.min(200, started.length())).contains("renting")) {
                timers.add(started.substring(0, Math.min(80, started.length())));
            }
        }

        assertThat(timers)
                .describedAs("and no timer anywhere calls the lettings, whatever the method it calls is" + " named")
                .isEmpty();
    }

    @Test
    @DisplayName("the store never deletes a tenancy for having run out")
    void norowIsDropped() throws IOException {
        String code = codeOf(STORE);

        // There is one delete, and it is the row being rewritten when a tenancy is renewed. A plot has one
        // tenancy at a time, so writing one replaces it.
        assertThat(code.split("sql\\.update\\(deleteTenancySql", -1).length - 1)
                .describedAs("the only place a tenancy row is removed is the line above the insert that"
                        + " replaces it. A second one would be a tenancy ended by deletion.")
                .isEqualTo(1);
        assertThat(code)
                .describedAs("a tenancy that has run out is kept, so a tenant who comes back next month is"
                        + " offered a renewal rather than a fresh start")
                .doesNotContain("runsAt")
                .doesNotContain("isBefore");
    }
}
