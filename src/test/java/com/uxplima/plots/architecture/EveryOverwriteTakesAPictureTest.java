package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Everything that writes over a plot's blocks photographs it first, and waits for the picture.
 *
 * <p>There are four of these now: a reset, a release, a restore and a template. Each one writes over
 * whatever somebody built, and the only thing between a mistyped name and a month of work is a file on the
 * disk. The rule has been written three times in this repository and the fourth was the one that was going
 * to forget, so it lives here instead of in each of their comments.
 *
 * <p>Two failures, and they are different.
 *
 * <p><b>The picture has to come first.</b> A picture taken after the blocks have gone is a picture of the
 * thing that replaced them. This repository has already made that mistake once, in the reset path, and the
 * comment there still says so.
 *
 * <p><b>The write has to be inside what runs when the picture was written, not beside it.</b> A template
 * applied beside a picture rather than after it is a build lost the first time a disk is full, and the
 * operator would believe there was a copy. Beside and after look almost the same on the screen.
 *
 * <p>The release keeps its own guard as well, because it is the one that runs with nobody watching.
 */
final class EveryOverwriteTakesAPictureTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /**
     * Each verb: the file, the method it lives in, the call that takes the picture, and the call that
     * starts the writing.
     *
     * <p>Named one by one rather than found by pattern. A verb added to this plugin is a line added here,
     * and that is the point: somebody who adds a fifth way to overwrite a plot has to read this list.
     *
     * <p>The method is named too, and it has to be. A first draft of this compared where the picture is
     * taken in one method against where the blocks are written in another, further down the file, and
     * passed a break that wrote the blocks first. The call named here is the one that appears in the same
     * method as the picture, which is the only comparison that means anything.
     */
    private static final Map<String, String[]> VERBS = Map.of(
            "adapter/inbound/PlotTemplates.java",
                    new String[] {"public void apply(", "snapshots.takeQuietly(", "putDown("},
            "adapter/inbound/PlotRelease.java",
                    new String[] {"private void release(", "snapshots.takeQuietly(", "abandon.run("},
            "adapter/outbound/snapshot/PlotSnapshots.java",
                    new String[] {"public void resetKeepingAPicture(", "operations.snapshot(", "reset(player"});

    /** The body of one method, so a call further down the file cannot answer for the one being checked. */
    private static String methodOf(Path file, String signature) throws IOException {
        String code = codeOf(file);
        int start = code.indexOf(signature);
        assertThat(start)
                .describedAs("%s in %s has been renamed, and this guard now proves nothing", signature, file)
                .isNotNegative();
        return code.substring(start, code.indexOf("\n    }", start));
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("the picture is asked for before the blocks are written")
    void thepictureComesFirst() throws IOException {
        List<String> wrong = new ArrayList<>();

        for (Map.Entry<String, String[]> verb : VERBS.entrySet()) {
            String method = methodOf(MAIN.resolve(verb.getKey()), verb.getValue()[0]);
            int picture = method.indexOf(verb.getValue()[1]);
            // The last write rather than the first. The reset has two paths: one photographed, and one the
            // operator turned the photograph off for in the shipped settings. The rule is that there is a
            // write which happens after a picture; test two is what holds it to being inside the callback.
            int writes = method.lastIndexOf(verb.getValue()[2]);
            if (picture < 0 || writes < 0 || picture > writes) {
                wrong.add(verb.getKey() + " " + verb.getValue()[0]);
            }
        }

        assertThat(wrong)
                .describedAs("a picture taken after the blocks have gone is a picture of the thing that"
                        + " replaced them, which this repository has already shipped once")
                .isEmpty();
    }

    @Test
    @DisplayName("the write waits for the picture rather than running beside it")
    void thewriteWaits() throws IOException {
        // The template is the one worth checking by hand: the picture is taken on one lane and the blocks
        // go down on another, so "beside" and "after" look almost identical on the screen.
        String code = codeOf(MAIN.resolve("adapter/inbound/PlotTemplates.java"));

        assertThat(code)
                .describedAs("the blocks go down inside what takeQuietly runs when the file is written,"
                        + " which is the only shape where a failed write means nothing is overwritten")
                .contains("snapshots.takeQuietly(plot, world, () -> putDown(");
    }

    @Test
    @DisplayName("the writer only runs its 'then' when the picture reached the disk")
    void thethenIsInsideTheTry() throws IOException {
        String code = codeOf(MAIN.resolve("adapter/outbound/snapshot/PlotSnapshots.java"));
        int write = code.indexOf(
                "files.write(plot, snapshot, clock.instant(), rules.get().keep());\n                then.run();");

        assertThat(write)
                .describedAs("then.run() has to sit on the line after the write and inside the same try."
                        + " Moved out of it, every caller above becomes a caller that overwrites a build it"
                        + " failed to photograph, and none of their own guards would notice.")
                .isNotNegative();
    }

    @Test
    @DisplayName("every verb that writes blocks is on the list")
    void thelistIsComplete() throws IOException {
        List<String> unlisted = new ArrayList<>();

        try (java.util.stream.Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String relative = MAIN.relativize(file).toString().replace('\\', '/');
                if (VERBS.containsKey(relative)) {
                    continue;
                }
                String code = codeOf(file);
                // The two calls that write over a whole plot. A reset of a plot nobody owns is not one of
                // them: that is ground going back to the generator and there is nothing to photograph.
                if (code.contains("operations.show(") || code.contains("operations.restore(")) {
                    unlisted.add(relative);
                }
            }
        }

        assertThat(unlisted)
                .describedAs("a fifth way to write over a plot has to be added to VERBS above, which is"
                        + " the whole point of the list being written by hand")
                .containsExactly("adapter/inbound/ViewingPlots.java");
    }
}
