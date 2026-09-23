package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A picture this plugin took can never push out a picture somebody asked for.
 *
 * <p>Requirement twenty seven says it in one line: a cap per plot, oldest dropped first, with the forced
 * ones counted separately so a reset can never push the only good snapshot out. The cap was there and the
 * separation was not, and the two together are worse than neither.
 *
 * <p>Work it through. A plot keeps five. An owner takes five pictures of a build they are proud of. They
 * then reset the plot five times over a week, tidying a corner each time, and the plugin takes one before
 * each reset because that is what it is for. At the end of the week the folder holds five pictures of an
 * empty plot and not one of the build. Every one of those deletions was the cap doing exactly what it was
 * told, and the snapshot that was worth having is the one it threw away.
 *
 * <p>Nobody reports that. It looks like the plugin working: pictures were taken, pictures were kept, the
 * number is right. It is only wrong in the one moment it matters, which is the moment somebody needs it.
 *
 * <p>So the kinds are counted apart, the kind lives in the name, and a name that says nothing reads as the
 * kind nothing automatic may touch. That last one is the safe way round on purpose: a picture kept by
 * mistake costs an operator some disk, and one dropped by mistake costs somebody their build.
 */
final class AResetCannotDropTheOnlyGoodPictureTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path FILES = MAIN.resolve(Path.of("adapter", "outbound", "snapshot", "SnapshotFiles.java"));

    private static final Path RUNNER = MAIN.resolve(Path.of("adapter", "outbound", "snapshot", "PlotSnapshots.java"));

    private static final Path KIND = MAIN.resolve(Path.of("domain", "snapshot", "SnapshotKind.java"));

    private static final Path CONFIG = Path.of("src", "main", "resources", "config.conf");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces, so a question is asked where it runs. */
    private static String bodyOf(String code, String signature) {
        int at = code.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "there is no method matching '%s' any more, so this guard is reading"
                                + " something that is not there",
                        signature)
                .isNotNegative();
        int open = code.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    @Test
    @DisplayName("the cap looks at one kind and never at the other")
    void thecapCountsTheKindsApart() throws IOException {
        String body = bodyOf(codeOf(FILES), "void dropOldest(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("without this, every picture the plugin takes before writing over a plot"
                        + " costs a picture somebody chose to keep, and a week of tidying leaves a folder"
                        + " of pictures of an empty plot")
                .contains("stored.kind().automatic()==kind.automatic()");
    }

    @Test
    @DisplayName("only the picture a person asked for is written as one")
    void onlyTheAskedForOneIsTaken() throws IOException {
        String code = codeOf(RUNNER);

        assertThat(code.split("SnapshotKind\\.TAKEN", -1).length - 1)
                .describedAs("a second writer marking its picture as one somebody asked for would be an"
                        + " automatic picture that nothing ever drops, which fills a disk from the other"
                        + " side")
                .isEqualTo(1);
        // A picture of a whole build is written by one method, so the kind is chosen where each caller asks
        // for it: by hand, before a quiet take, and before a reset or clear.
        assertThat(bodyOf(code, "public void take(").replaceAll("\\s+", ""))
                .describedAs("and it is the one a player typed a command for")
                .contains("SnapshotKind.TAKEN");
        assertThat(bodyOf(code, "public void takeQuietly(").replaceAll("\\s+", ""))
                .contains("SnapshotKind.FORCED");
        assertThat(bodyOf(code, "void rewriteKeepingAPicture(").replaceAll("\\s+", ""))
                .contains("SnapshotKind.FORCED");
    }

    @Test
    @DisplayName("a name that says nothing reads as the kind nothing automatic may drop")
    void anunmarkedNameIsTheSafeKind() throws IOException {
        String body = bodyOf(codeOf(KIND), "SnapshotKind of(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("a picture kept by mistake costs an operator some disk. One dropped by"
                        + " mistake costs somebody their build, so the kind that falls out of the bottom"
                        + " has to be the kept one")
                .endsWith("returnTAKEN;}")
                .describedAs("and the kept one is never matched by a suffix, or a file called"
                        + " something-taken would be read by a rule nobody wrote it for")
                .contains("kind!=TAKEN");
    }

    @Test
    @DisplayName("both numbers are an operator's, and both are in the file they read")
    void bothCapsAreWrittenDown() throws IOException {
        assertThat(Files.readString(CONFIG, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", ""))
                .describedAs("one number covering both kinds is the defect this guard exists for, and an"
                        + " operator who cannot see the second number does not know there are two")
                .containsPattern("(?m)^\\s*keep\\s*=")
                .containsPattern("(?m)^\\s*keep-automatic\\s*=");
    }
}
