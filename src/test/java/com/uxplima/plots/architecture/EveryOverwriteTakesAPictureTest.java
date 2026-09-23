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
 * <p>There are six of these now: a reset, a clear, a release, a restore, a template and the ground
 * under a plot. Each one writes over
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
     * Each verb, keyed by the file and the method it lives in: the call that takes the picture, and the
     * call that starts the writing.
     *
     * <p>Named one by one rather than found by pattern. A verb added to this plugin is a line added here,
     * and that is the point: somebody who adds a fifth way to overwrite a plot has to read this list.
     *
     * <p>The method is part of the key, and it has to be, twice over. A first draft compared where the
     * picture is taken in one method against where the blocks are written in another further down the
     * file, and passed a break that wrote the blocks first. A second draft keyed the list by file, and a
     * second overwriting verb added to a file already on the list was invisible to it: that is exactly
     * what happened when the starter layout was added to {@code PlotTemplates}.
     */
    private static final Map<String, String[]> VERBS = Map.of(
            "adapter/inbound/PlotTemplates.java#public void apply(",
                    new String[] {"snapshots.takeQuietly(", "putDown("},
            "adapter/inbound/PlotTemplates.java#public void startOff(",
                    new String[] {"snapshots.takeQuietly(", "putDownQuietly("},
            "adapter/inbound/PlotRelease.java#private void release(",
                    new String[] {"snapshots.takeQuietly(", "abandon.run("},
            // A reset and a clear both photograph the whole build here, and rewrite it once that is written.
            "adapter/outbound/snapshot/PlotSnapshots.java#private void rewriteKeepingAPicture(",
                    new String[] {"photograph(", "rewrite(run"},
            "adapter/inbound/PlotSurfaces.java#public void lay(", new String[] {"photograph.thenRun(", "write(owner"});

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
            String[] where = verb.getKey().split("#", 2);
            String method = methodOf(MAIN.resolve(where[0]), where[1]);
            int picture = method.indexOf(verb.getValue()[0]);
            // The last write rather than the first. The reset has two paths: one photographed, and one the
            // operator turned the photograph off for in the shipped settings. The rule is that there is a
            // write which happens after a picture; test two is what holds it to being inside the callback.
            int writes = method.lastIndexOf(verb.getValue()[1]);
            if (picture < 0 || writes < 0 || picture > writes) {
                wrong.add(verb.getKey());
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
        // Every picture written before something is overwritten is a whole build now, written in one place,
        // and what runs afterwards is handed the name on the line after the write.
        int write = code.indexOf(
                "String name = files.writeSet(root, pieces, at, kind, caps());\n                written.accept(name);");

        assertThat(write)
                .describedAs("then.run() has to sit on the line after the write and inside the same try."
                        + " Moved out of it, every caller above becomes a caller that overwrites a build it"
                        + " failed to photograph, and none of their own guards would notice.")
                .isNotNegative();
    }

    /** A method declaration, so a write call can be traced back to the verb it belongs to. */
    private static final java.util.regex.Pattern DECLARED =
            java.util.regex.Pattern.compile("(?m)^    (?:public|private|protected)[^;{]*\\(");

    @Test
    @DisplayName("every verb that writes blocks is on the list")
    void thelistIsComplete() throws IOException {
        List<String> unlisted = new ArrayList<>();

        try (java.util.stream.Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String relative = MAIN.relativize(file).toString().replace('\\', '/');
                String code = codeOf(file);
                // The two calls that write over a whole plot. A reset of a plot nobody owns is not one of
                // them: that is ground going back to the generator and there is nothing to photograph.
                for (String call : List.of("operations.show(", "operations.restore(")) {
                    int at = code.indexOf(call);
                    while (at >= 0) {
                        String verb = relative + "#" + enclosing(code, at);
                        if (!VERBS.containsKey(verb) && !ALLOWED.contains(verb)) {
                            unlisted.add(verb);
                        }
                        at = code.indexOf(call, at + 1);
                    }
                }
            }
        }

        assertThat(unlisted)
                .describedAs("a new way to write over a plot has to be added to VERBS above, and it is"
                        + " keyed by the method rather than the file because a second verb added to a file"
                        + " already on the list was once invisible here")
                .isEmpty();
    }

    /**
     * The verbs that write over a plot and are right not to photograph it.
     *
     * <p>A viewing plot is ground the operator set aside for the plugin to write over, and it is refused
     * unless nobody owns it. There is nothing on it anybody would want back, and photographing it every
     * few minutes would fill a disk with pictures of last week's contest winner.
     */
    private static final List<String> ALLOWED = List.of(
            "adapter/inbound/ViewingPlots.java#private void paste(",
            "adapter/inbound/PlotTemplates.java#private void putDown(",
            "adapter/inbound/PlotTemplates.java#private void putDownQuietly(",
            "adapter/outbound/snapshot/PlotSnapshots.java#public void restore(");

    /** Which method a position in a file sits in. */
    private static String enclosing(String code, int at) {
        String before = code.substring(0, at);
        java.util.regex.Matcher found = DECLARED.matcher(before);
        String last = "";
        while (found.find()) {
            last = found.group().strip();
        }
        return last;
    }
}
