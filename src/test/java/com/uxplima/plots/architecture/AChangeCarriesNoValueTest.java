package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What crosses the network says what changed and never what it changed to.
 *
 * <p>The obvious way to write this is to put the thing in the message. A plot was renamed, so send the
 * name; somebody voted, so send the vote. It saves the other server a read, it is one line, and it is
 * wrong in a way that only shows up on a busy estate.
 *
 * <p>A message carrying a value is a second copy of the truth travelling beside the first, over a
 * different path, arriving in a different order. Two servers that both write and both broadcast will
 * disagree the first time anybody claims and renames a plot in the same second, and the one that ends up
 * in the database is whichever message happened to land last. Nothing can be rebuilt from that, because
 * both servers believe they are right.
 *
 * <p>A tap on the shoulder cannot disagree with anything. The reader goes and looks, and the database is
 * already the one answer.
 *
 * <p>It is also what makes the transport swappable: a tap can be a Redis frame or a row in a table, and
 * the third transport somebody writes cannot get this wrong because there is nothing to get wrong.
 */
final class AChangeCarriesNoValueTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path PORT = MAIN.resolve(Path.of("application", "port", "Estate.java"));

    private static final Path CHANGE = MAIN.resolve(Path.of("domain", "network", "Change.java"));

    private static final Path HEARD = MAIN.resolve(Path.of("domain", "network", "Heard.java"));

    private static final Path HANDLER = MAIN.resolve(Path.of("adapter", "inbound", "HeardFromTheEstate.java"));

    private static final Path CHANNEL = MAIN.resolve(Path.of("adapter", "outbound", "network", "ChannelEstate.java"));

    private static final Path TABLE = MAIN.resolve(Path.of("adapter", "outbound", "network", "TableEstate.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("a message is a kind and an id, and carries nothing else")
    void amessageCarriesNothing() throws IOException {
        assertThat(codeOf(PORT))
                .describedAs("a payload on this method is the second copy of the truth. There is room for"
                        + " one more argument and that is exactly the problem.")
                .contains("void tell(Change what, String about)");
        assertThat(codeOf(HEARD))
                .describedAs("and the same on the way in: an id, who sent it, what kind, and which thing")
                .contains("public record Heard(long id, String sender, Change what, String about)");
    }

    @Test
    @DisplayName("the kinds are kinds of thing, not values")
    void thekindsAreKinds() throws IOException {
        String code = codeOf(CHANGE);
        List<String> valuey = new ArrayList<>();

        // A kind named after a value is the first step to carrying one. PLOT_RENAMED invites a name;
        // PLOT does not.
        for (String smell : List.of("_TO", "_IS", "_SET", "VALUE", "NAME_")) {
            if (code.contains(smell)) {
                valuey.add(smell);
            }
        }

        assertThat(valuey).isEmpty();
    }

    @Test
    @DisplayName("every answer to a message is to read it again")
    void everyAnswerIsAReRead() throws IOException {
        String code = codeOf(HANDLER);

        assertThat(code)
                .describedAs(
                        "a handler that applied something it was handed would be a second writer" + " racing the first")
                .doesNotContain("save(")
                .doesNotContain("write(")
                .doesNotContain("put(");
        assertThat(code)
                .describedAs("the handler holds nothing but things to run again, so there is nothing for"
                        + " a value to be applied to")
                .contains("Runnable rereadPlots");
    }

    @Test
    @DisplayName("a channel keeps no backlog, and the table keeps one")
    void thebacklogBelongsToTheTable() throws IOException {
        // Two transports, two different problems, and giving the channel the table's answer is a defect
        // rather than an extra. A table's ids are shared and numbered, so a server has to remember where
        // it was. A channel's are each server's own count, so two senders both reach five, and a shared
        // high water mark would swallow the second one's message for ever. It delivers each frame once,
        // so there is nothing to remember at all.
        assertThat(codeOf(CHANNEL))
                .describedAs("a channel with a backlog silently loses every second sender's messages")
                .doesNotContain("Backlog");
        assertThat(codeOf(TABLE))
                .describedAs("and a table without one reads the same rows for ever")
                .contains("backlog.unseen(");
        assertThat(codeOf(CHANNEL))
                .describedAs("both of them skip their own, which is the half they do share")
                .contains("inbox.notMine(");
        assertThat(codeOf(TABLE)).contains("inbox.notMine(");
    }

    @Test
    @DisplayName("nothing outside the transport builds a message")
    void oneWayOut() throws IOException {
        List<String> senders = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String name = file.getFileName().toString();
                if (name.equals("Estate.java")
                        || name.equals("TableEstate.java")
                        || name.equals("ChannelEstate.java")
                        || name.equals("AloneEstate.java")
                        || name.equals("PluginModule.java")) {
                    continue;
                }
                if (codeOf(file).contains(".tell(Change.")) {
                    senders.add(name);
                }
            }
        }

        assertThat(senders)
                .describedAs("the composition root is the one place that knows both that something"
                        + " happened and that there are other servers. A use case that told the estate"
                        + " would be a use case that cannot be tested without one.")
                .isEmpty();
    }
}
