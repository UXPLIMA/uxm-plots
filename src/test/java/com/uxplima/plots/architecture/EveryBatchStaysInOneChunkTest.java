package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A batch of block work stays in the chunk it was handed to a region for.
 *
 * <p>This is the sentence in requirement twenty five that reads like a detail about a file format: a
 * snapshot is split at chunk boundaries. It is not about the file. A chunk is what a Folia region owns, so
 * a walk that crosses a chunk line mid batch is a thread writing blocks another thread owns.
 *
 * <p>The plugin did exactly that and said the opposite. The cursor walked the plot in strips, down the
 * whole depth and then along, and a strip of a sixty four block plot crosses a chunk line four times. A
 * batch of twenty thousand touched four chunks and asked the server for permission on one of them. The
 * cursor's own comment said it touched a handful of chunks and that this was what kept a region from being
 * asked for blocks it does not own, which is the wrong way round: <b>a handful is the problem.</b>
 *
 * <p>Nothing would report it. Paper is one thread and forgives it entirely; Folia throws, on a server
 * nobody has run yet, at a moment nobody can reproduce.
 *
 * <p>The order lives in one place, which is the other half. A snapshot decodes its runs by counting along
 * the same walk, and when the two disagreed every restored block came back from the wrong place. That is a
 * plot rebuilt inside out rather than an error, and the round trip test is what found it.
 */
final class EveryBatchStaysInOneChunkTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path QUEUE = MAIN.resolve(Path.of("adapter", "outbound", "work", "PlotWorkQueue.java"));

    private static final Path SNAPSHOT = MAIN.resolve(Path.of("domain", "snapshot", "BlockSnapshot.java"));

    private static final Path SCAN = MAIN.resolve(Path.of("adapter", "outbound", "work", "ScanIntoSnapshot.java"));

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
    @DisplayName("a batch stops at the chunk line rather than walking through it")
    void abatchStopsAtTheChunkLine() throws IOException {
        String body = bodyOf(codeOf(QUEUE), "void runBatch(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("the region was asked for the block the batch started on and no other. Paper"
                        + " is one thread and forgives this entirely; Folia throws, on a server nobody has"
                        + " run yet, at a moment nobody can reproduce")
                .contains("job.cursor.chunkX()!=chunkX")
                .contains("job.cursor.chunkZ()!=chunkZ")
                .contains("break;");
    }

    @Test
    @DisplayName("the region is asked for the block the cursor is standing on")
    void theregionIsAskedForWhereTheCursorStands() throws IOException {
        String body = bodyOf(codeOf(QUEUE), "void scheduleNextBatch(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("a location built from anything but the cursor would be permission for a"
                        + " chunk the work is not in, which is the same defect from the other end")
                .contains("job.cursor.x(),job.cursor.y(),job.cursor.z()")
                .contains("scheduler.region(");
    }

    @Test
    @DisplayName("one order, and the snapshot does not keep its own copy of it")
    void oneOrderAndNoSecondCopy() throws IOException {
        String body = bodyOf(codeOf(SNAPSHOT), "long indexOf(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("this held its own arithmetic once. The day the cursor started going chunk"
                        + " by chunk it went on reading the old order, and every restored block would have"
                        + " come back in the wrong place")
                .contains("BlockWalk.indexOf(")
                .doesNotContain("*")
                .doesNotContain("bounds.depth()");
    }

    @Test
    @DisplayName("a run is cut where the world is, before the block on the far side is taken")
    void arunIsCutAtTheChunkLine() throws IOException {
        String body = bodyOf(codeOf(SCAN), "boolean visit(").replaceAll("\\s+", "");

        assertThat(body.indexOf("builder.newChunk()"))
                .describedAs("cut after the block was taken, the run would already reach across the line"
                        + " and the cut would fall in the wrong place by one block")
                .isNotNegative()
                .isLessThan(body.indexOf("builder.accept("));
    }
}
