package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A viewing copy is never put down on ground somebody owns.
 *
 * <p>This is the worst thing this plugin could do to anybody. Every other defect costs a refusal, a wrong
 * number or a message in the wrong language; this one deletes a build somebody spent a month on, and they
 * find out a week later. There is no undo, because the plot's own snapshots are capped and the one that
 * falls off is the oldest.
 *
 * <p>The operator names the viewing plots by hand, so the list is exactly as right as whoever typed it, and
 * a plot that was free the day they typed it is a plot somebody claims a fortnight later. So the question
 * is asked every time a plot is taken out of the pool rather than once when the file is read, and it is
 * asked of the plot store rather than of the list.
 *
 * <p>The refusal is silent to the player and loud in the doctor. The player did nothing wrong and would not
 * know what to do with the reason; the operator wrote the setting, and the doctor is the line they read
 * after they write it.
 */
final class NoViewingCopyLandsOnSomebodysPlotTest {

    private static final Path VIEWING =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "ViewingPlots.java");

    private String viewing() throws IOException {
        return Files.readString(VIEWING, StandardCharsets.UTF_8);
    }

    /** The body of a method, cut out so a mention elsewhere in the file cannot pass a test. */
    private String methodOf(String signature) throws IOException {
        String source = viewing();
        int start = source.indexOf(signature);
        assertThat(start)
                .describedAs("%s has been renamed or removed, and this guard now proves nothing", signature)
                .isNotNegative();
        return source.substring(start, source.indexOf("\n    }", start));
    }

    @Test
    @DisplayName("ground is only set aside when the plot store says nobody holds it")
    void thestoreIsAsked() throws IOException {
        assertThat(methodOf("private boolean isSetAside(PlotId plot)"))
                .describedAs("a plot that was free when the operator typed it is a plot somebody claims a"
                        + " fortnight later, so the plot store is what answers this and not the list")
                .contains("plots.find(plot).isEmpty()");
    }

    @Test
    @DisplayName("every plot taken out of the pool has been asked about")
    void everyTakeAsks() throws IOException {
        assertThat(methodOf("private Optional<PlotId> take(UUID viewer)"))
                .describedAs("asking once when the file is read would be asking about a fortnight ago."
                        + " Every take asks again, and a plot that has been claimed since is skipped.")
                .contains("if (!isSetAside(plot))");
    }

    @Test
    @DisplayName("nothing is pasted anywhere but a plot that came out of the pool")
    void onlyPooledGroundIsWritten() throws IOException {
        String source = viewing();
        // Packed, because the formatter is free to break a call chain across lines and a guard that matched
        // the formatted text would pass the very thing it exists to catch. That has happened here before.
        String packed = source.replaceAll("\\s+", "");

        assertThat(packed)
                .describedAs("the two calls that write blocks name the plot the pool handed back. A paste"
                        + " that named the build's own plot would write a contest winner over whoever owns"
                        + " that ground now, which is the same defect wearing a different hat.")
                .contains("operations.show(onto,world,kept,")
                .doesNotContain("operations.show(build.plot()")
                .doesNotContain("operations.reset(build.plot()");
    }

    @Test
    @DisplayName("a lease is never written down")
    void noleaseSurvivesARestart() throws IOException {
        String source = viewing();

        // The plot store is read here, and has to be: that is how the claimed check works. What must not
        // exist is anything that writes, which is what would turn a lease into a row.
        assertThat(source)
                .describedAs("a lease that survived a restart would be a plugin holding ground for"
                        + " somebody who logged off in March. Whatever is standing on a viewing plot after"
                        + " a restart is written over by the next person who asks to look at something.")
                .doesNotContain(".save(")
                .doesNotContain("Database")
                .doesNotContain("LeaseRepository");
        assertThat(source)
                .describedAs("held in memory and by a clock, so a viewing plot comes back on its own")
                .contains("private final Map<PlotId, Lease> leases = new ConcurrentHashMap<>();");
    }
}
