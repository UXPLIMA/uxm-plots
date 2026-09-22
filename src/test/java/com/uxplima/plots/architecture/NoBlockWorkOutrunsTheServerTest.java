package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * No batch of block work runs while the server is behind.
 *
 * <p>A batch is a fixed amount of work per turn, and that is only half of what a busy server needs. A
 * server whose turns are already late gets further behind for as long as it is pushed, and a plot reset is
 * half a million blocks of pushing. Four players resetting at once on a full server is the shape of it:
 * each of them is polite on its own and together they are the reason nobody can move.
 *
 * <p>The plugin already had this rule for the work nobody asked for. Generating chunks ahead of players
 * stops under a floor, and has since it was written. The work a player <i>did</i> ask for had no floor at
 * all, which is the wrong way round: the background job can wait all day and the foreground one is the one
 * pushing half a million writes through a server that is already struggling.
 *
 * <p><b>It is a wait and never a refusal.</b> The job keeps its place and its cursor. A reset that gave up
 * halfway because the server hiccuped would leave a plot half one thing and half another, and that is worse
 * than either finishing or never starting.
 *
 * <p><b>And the person who asked is told.</b> Somebody who typed a reset, read that it had started and then
 * watched nothing happen for forty seconds types it again, and the second one queues behind the first.
 * Silence is how one pause becomes two jobs.
 */
final class NoBlockWorkOutrunsTheServerTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path QUEUE = MAIN.resolve(Path.of("adapter", "outbound", "work", "PlotWorkQueue.java"));

    private static final Path SETTINGS = MAIN.resolve(Path.of("adapter", "outbound", "PluginSettings.java"));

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
    @DisplayName("the server is asked before a batch is handed to a region, not after")
    void theserverIsAskedFirst() throws IOException {
        String body = bodyOf(codeOf(QUEUE), "void scheduleNextBatch(").replaceAll("\\s+", "");

        assertThat(body.indexOf("headroom.enough()"))
                .describedAs("asked after the batch was handed over, this would be a queue that reads a"
                        + " number and pushes the work through anyway")
                .isNotNegative()
                .isLessThan(body.indexOf("scheduler.region("));
    }

    @Test
    @DisplayName("a held job waits and is never given up on")
    void aheldJobIsNotLost() throws IOException {
        String body = bodyOf(codeOf(QUEUE), "void holdBack(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("a reset that gave up halfway because the server hiccuped would leave a plot"
                        + " half one thing and half another, which is worse than either answer")
                .contains("scheduleNextBatch(job)")
                .doesNotContain("finish(")
                .doesNotContain("running.remove(");
    }

    @Test
    @DisplayName("the person who asked is told once per hold, and the branch is what makes it once")
    void theownerIsToldOncePerHold() throws IOException {
        String body = bodyOf(codeOf(QUEUE), "void holdBack(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("said once per try instead of once per hold, this is a line a second for as"
                        + " long as the server is busy, which is the plugin adding to the noise it is"
                        + " holding back to stay out of")
                .contains("if(!job.held){job.held=true;whenHeld.accept(");
    }

    @Test
    @DisplayName("one job at a time on one plot, asked before the next is taken off the queue")
    void onejobAtATimePerPlot() throws IOException {
        String body = bodyOf(codeOf(QUEUE), "void startNextIfIdle(").replaceAll("\\s+", "");

        // Requirement twenty three asks for a second request to queue rather than race. The behaviour is
        // tested in PlotWorkQueueTest and the test that names it cannot actually see this: a scheduler
        // double that runs everything on the calling thread finishes each job before the next line, so a
        // queue with no idle check passes it. Two jobs interleaving their batches over one plot is a
        // thing only a real server can do, and what it leaves behind is a plot that is half one operation
        // and half the other.
        assertThat(body.indexOf("if(running.containsKey(plot)){return;}"))
                .describedAs("the question has to be asked before the queue is polled, or a second job is"
                        + " taken off the queue and then lost, and the plot it was about keeps whatever"
                        + " the first one left")
                .isNotNegative()
                .isLessThan(body.indexOf("queue.pollFirst()"));
        assertThat(body)
                .describedAs("and the job that is starting has to be written down as running, or the"
                        + " question above answers no for every job that follows it")
                .contains("running.put(plot,next);");
    }

    @Test
    @DisplayName("an operator cannot set a floor under which nothing works anyway")
    void thefloorHasALowest() throws IOException {
        String body = bodyOf(codeOf(SETTINGS), "public Work {").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("under five ticks a second nothing on the server is working, and a plugin"
                        + " pushing half a million block writes through it is making sure it stays that"
                        + " way. There is no number that turns this off")
                .contains("Math.max(LOWEST_FLOOR");
    }

    @Test
    @DisplayName("the finished line counts every batch, which it did not")
    void thecountIsTheWholeJob() throws IOException {
        String code = codeOf(QUEUE);

        assertThat(bodyOf(code, "void runBatch(").replaceAll("\\s+", ""))
                .describedAs("counted on the batch, a job of more than one batch reports the last one. A"
                        + " reset of half a million blocks told the player it had changed four thousand,"
                        + " which is plausible enough that nobody would ever report it")
                .contains("job.changed++");
        assertThat(bodyOf(code, "void finish(").replaceAll("\\s+", "")).contains("job.changed");
    }
}
