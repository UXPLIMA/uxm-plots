package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Crossing servers: the note is written first, nobody is sent nowhere, and the note goes stale.
 *
 * <p>Three rules, and each of them is a different way for a player to end up somewhere they did not ask
 * to be.
 *
 * <p><b>The note is written before the transfer.</b> A proxy moves a player in milliseconds. Written
 * afterwards, the note is for a transfer that has already happened: the player lands on the other server,
 * that server looks for a note, finds nothing, and leaves them at its spawn. It works perfectly on a test
 * network where both servers are the same machine and the transfer takes a moment longer than the write.
 *
 * <p><b>Nobody is sent to a server that has not said it has the world.</b> Sending them anyway puts them
 * somewhere they did not ask to be with a note that cannot be used, which is worse than being told the
 * plot cannot be reached.
 *
 * <p><b>The note goes stale.</b> A failed transfer leaves one, and a note that never expired would put
 * somebody on a plot weeks later when they happened to log in. Nothing would look wrong: the note is
 * doing exactly what it was written to do.
 */
final class ANoteIsWrittenBeforeTheTransferTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path VISITS = MAIN.resolve(Path.of("adapter", "inbound", "CrossServerVisits.java"));

    private static final Path HANDOFF = MAIN.resolve(Path.of("domain", "across", "Handoff.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** The body of a method, so a call elsewhere in the file cannot answer for this one. */
    private static String methodOf(Path file, String signature) throws IOException {
        String code = codeOf(file);
        int start = code.indexOf(signature);
        assertThat(start)
                .describedAs("%s has been renamed, and this guard now proves nothing", signature)
                .isNotNegative();
        return code.substring(start, code.indexOf("\n    }", start));
    }

    @Test
    @DisplayName("the note is written before the player is sent")
    void thenoteComesFirst() throws IOException {
        String send = methodOf(VISITS, "public boolean send(");
        int note = send.indexOf("estate.onTheirWay(");
        int sent = send.indexOf("connect(");

        assertThat(note).describedAs("sending has to leave a note").isNotNegative();
        assertThat(sent).isNotNegative();
        assertThat(note)
                .describedAs("a proxy moves a player in milliseconds, and a note written afterwards is a"
                        + " note for a transfer that has already happened")
                .isLessThan(sent);
    }

    @Test
    @DisplayName("nobody is sent before a server has said it has the world")
    void theworldIsFoundFirst() throws IOException {
        String send = methodOf(VISITS, "public boolean send(");
        int asked = send.indexOf("estate.whoHas(");
        int note = send.indexOf("estate.onTheirWay(");

        assertThat(asked)
                .describedAs("sending somebody to a server that has not said it has the world puts them"
                        + " somewhere they did not ask to be with a note that cannot be used")
                .isNotNegative();
        assertThat(asked).isLessThan(note);
        assertThat(send)
                .describedAs("and nothing is written or sent when nobody has it")
                .contains("if (server.isEmpty()) {");
    }

    @Test
    @DisplayName("a note that has gone stale is not acted on")
    void astaleNoteIsDropped() throws IOException {
        String arrived = methodOf(VISITS, "java.util.function.Predicate<String> worldIsHere,");
        int asked = arrived.indexOf("stillMeantAt(");
        int stops = arrived.indexOf("return;", asked);
        int acts = arrived.indexOf("takeThemThere.accept(");

        assertThat(asked)
                .describedAs("a failed transfer leaves a note, and one that never expired would put"
                        + " somebody on a plot weeks later with nothing anywhere looking wrong")
                .isNotNegative();
        // Asking is not enough. A first draft of this checked only that the question was asked, and
        // would have passed a version that asked it, wrote the answer to the log, and went ahead anyway,
        // which is exactly how somebody "keeps the diagnostics" while removing the rule.
        assertThat(stops)
                .describedAs("asking and then carrying on is not a check")
                .isNotNegative();
        assertThat(stops).isLessThan(acts);
        assertThat(codeOf(HANDOFF))
                .describedAs("measured from when it was written: the one thing certainly true is when the"
                        + " button was pressed")
                .contains("madeAt.plus(within)");
    }

    @Test
    @DisplayName("a note is taken rather than read, so it cannot be acted on twice")
    void thenoteIsTaken() throws IOException {
        String store = codeOf(MAIN.resolve(Path.of("adapter", "outbound", "store", "SqlAcrossServers.java")));
        int read = store.indexOf("sql.query(selectTravelSql");
        int taken = store.indexOf("sql.update(deleteTravelSql, statement -> statement.setString(1, player");

        assertThat(read).isNotNegative();
        assertThat(taken)
                .describedAs("deleted in the same transaction as the read, whether or not the caller uses"
                        + " it. A note left behind by a server that decided against it is a note that"
                        + " acts a week later.")
                .isGreaterThan(read);
    }
}
