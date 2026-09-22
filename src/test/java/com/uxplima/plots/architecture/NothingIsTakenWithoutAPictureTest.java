package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Nothing this plugin takes back on its own is taken without a picture of it first.
 *
 * <p>Releasing a plot because its owner has not logged in for three months is the only thing in this
 * plugin that destroys somebody's work without anybody pressing anything. It is off in the shipped file,
 * and the reason an operator can ever turn it on is that the build is photographed first and the plot is
 * only taken once that picture is on the disk.
 *
 * <p>Two things are guarded and they are different failures.
 *
 * <p>The picture has to come first. A picture taken after the reset is a picture of an empty plot, which is
 * the mistake this repository has already made once, in the reset path, and the comment there still says
 * so. It would be made again here by anybody who moved the snapshot call for tidiness.
 *
 * <p>And the take has to be inside what runs when the picture was written. A release that photographed the
 * plot and carried on regardless is a release that deletes a build it failed to photograph, which is worse
 * than not photographing at all: the operator believes there is a copy.
 *
 * <p>Requirement twenty six: the plugin takes a snapshot before any reset, clear, template or delete.
 */
final class NothingIsTakenWithoutAPictureTest {

    private static final Path RELEASE =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "PlotRelease.java");

    private static final Path SNAPSHOTS = Path.of(
            "src", "main", "java", "com", "uxplima", "plots", "adapter", "outbound", "snapshot", "PlotSnapshots.java");

    @Test
    @DisplayName("the picture is asked for before the plot is taken")
    void thepictureComesFirst() throws IOException {
        String source = Files.readString(RELEASE, StandardCharsets.UTF_8);

        int picture = source.indexOf("snapshots.takeQuietly(");
        int take = source.indexOf("abandon.run(");

        assertThat(picture).describedAs("releasing a plot has to photograph it").isPositive();
        assertThat(picture)
                .describedAs("A picture taken after the plot is gone is a picture of an empty plot. This"
                        + " repository has made that mistake once already, in the reset path.")
                .isLessThan(take);
    }

    @Test
    @DisplayName("the plot is taken inside what runs when the picture was written, not beside it")
    void thetakeWaitsForTheWrite() throws IOException {
        String source = Files.readString(RELEASE, StandardCharsets.UTF_8);

        int opened = source.indexOf("snapshots.takeQuietly(");
        int take = source.indexOf("abandon.run(");
        int closed = source.indexOf("});", opened);

        assertThat(take)
                .describedAs("A release that photographs the plot and carries on regardless deletes a build"
                        + " it failed to photograph, which is worse than not photographing at all: the"
                        + " operator believes there is a copy.")
                .isBetween(opened, closed);
    }

    @Test
    @DisplayName("a picture that could not be written runs nothing afterwards")
    void afailedWriteRunsNothing() throws IOException {
        String source = Files.readString(SNAPSHOTS, StandardCharsets.UTF_8);

        int write = source.indexOf("private void writeThen(");
        int caught = source.indexOf("catch (IOException", write);
        int runs = source.indexOf("then.run();", write);

        assertThat(runs)
                .describedAs("the quiet take has to run what it was given")
                .isPositive();
        assertThat(runs)
                .describedAs("what runs afterwards has to be inside the try, or a write that threw would"
                        + " still let the plot be taken")
                .isLessThan(caught);
    }
}
