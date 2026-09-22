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
 * This plugin holds two credentials, and nothing here ever writes either one down.
 *
 * <p>Anybody holding one can post into that channel as the server, for ever, and there is no way
 * afterwards to tell where it leaked from. It is a password that looks like a link, which is exactly why
 * it gets treated like a link.
 *
 * <p>The leak this guards against is not somebody printing it on purpose. It is the ordinary shape of a
 * failure message. The library's own constructor writes {@code "malformed webhook URL: " + url} into its
 * exception, and a plugin that logged that exception's message, or let it out of a load, would put the
 * address in the console. Operators paste consoles into support threads.
 *
 * <p>So the exception is caught where the webhook is built, and what is reported is the event's name. An
 * operator with an event name and a status code can fix anything that is wrong with their setup; an
 * operator with a leaked address has a channel anybody can post to and no way to know who has it.
 *
 * <p>The second is the Redis address, which carries a password and reaches a machine that holds the whole
 * estate's chatter. Same rule, same reasons, and the same failure shape: a bad URI puts itself into the
 * exception the client throws.
 *
 * <p>The shipped files have both empty, and the plugin's own git ignores an operator's copy: "no secret in
 * version control" is a rule about this repository, and these are the only two places in this plugin that
 * could break it.
 *
 * <p>Requirement eighty two: a webhook carries its address, and an address is a credential.
 */
final class NoCredentialIsEverWrittenDownTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path SENDER = MAIN.resolve(Path.of("adapter", "outbound", "Announcements.java"));

    private static final Path SHIPPED = Path.of("src", "main", "resources", "discord.conf");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("nothing logged names the address, or the failure that carries it")
    void nothingLogsIt() throws IOException {
        String code = codeOf(SENDER);
        List<String> leaks = new ArrayList<>();

        // The variable holding the address, and the two ways a failure's own text reaches a log.
        for (String leaking : List.of("url)", "url,", "url+", "+url", ".getMessage()", "malformed)")) {
            if (isLogged(code, leaking)) {
                leaks.add(leaking);
            }
        }

        assertThat(leaks)
                .describedAs("the library writes the address into its own exception message, so logging"
                        + " that exception puts the credential in a console operators paste into support"
                        + " threads")
                .isEmpty();
    }

    @Test
    @DisplayName("a malformed address is caught where the webhook is built")
    void malformedIsCaught() throws IOException {
        String code = codeOf(SENDER);

        assertThat(code)
                .describedAs("uncaught, it comes out of the load with the address in its message")
                .contains("catch (IllegalArgumentException malformed)");
        assertThat(code)
                .describedAs("and what is reported is the event, which is enough to fix a setup")
                .contains("that is not a web address");
    }

    @Test
    @DisplayName("what a failure reports is a class name and a status, never a message")
    void failuresReportShapes() throws IOException {
        String code = codeOf(SENDER);

        assertThat(code)
                .describedAs("a throwable's message is the one field that can carry the address")
                .contains("failed.getClass().getSimpleName()");
    }

    @Test
    @DisplayName("the shipped file carries no address at all")
    void theshippedFileIsEmpty() throws IOException {
        String shipped = Files.readString(SHIPPED, StandardCharsets.UTF_8);

        assertThat(shipped)
                .describedAs("no secret in version control, and this is the one file in this plugin that"
                        + " could hold one")
                .doesNotContain("discord.com/api/webhooks")
                .doesNotContain("discordapp.com/api/webhooks")
                .doesNotContain("https://");
        for (com.uxplima.plots.domain.notice.Announcement event :
                com.uxplima.plots.domain.notice.Announcement.values()) {
            assertThat(shipped)
                    .describedAs("%s ships with no address, which is off", event.id())
                    .contains(event.id());
        }
    }

    @Test
    @DisplayName("nothing logged names the Redis address, or the failure that carries it")
    void theredisAddressIsNeverLogged() throws IOException {
        Path root = MAIN.resolve(Path.of("bootstrap", "PluginModule.java"));
        String code = codeOf(root);
        List<String> leaks = new ArrayList<>();

        for (String leaking : List.of("redisUri()", "network.redisUri", "wrong.getMessage()")) {
            if (isLogged(code, leaking)) {
                leaks.add(leaking);
            }
        }

        assertThat(leaks)
                .describedAs("a bad URI puts itself into the exception the Redis client throws, and that"
                        + " URI carries a password")
                .isEmpty();
        assertThat(code)
                .describedAs("what is reported is the shape of the failure, which is enough to fix a setup")
                .contains("wrong.getClass().getSimpleName()");
    }

    @Test
    @DisplayName("the shipped configuration carries no Redis address either")
    void theshippedConfigIsEmpty() throws IOException {
        String shipped = Files.readString(Path.of("src", "main", "resources", "config.conf"), StandardCharsets.UTF_8);
        // Read without the comments, because the comments are where the format is shown to an operator.
        // A guard that failed on a file explaining itself teaches people to stop explaining, and this
        // suite has made that mistake once already.
        String settings = shipped.replaceAll("(?m)^\\s*#[^\\n]*$", "");

        assertThat(settings)
                .describedAs("no secret in version control")
                .contains("redis-uri = \"\"")
                .doesNotContain("redis://");
    }

    @Test
    @DisplayName("nothing anywhere else in the plugin touches a webhook")
    void oneClassOnly() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(SENDER)) {
                    continue;
                }
                if (codeOf(file).contains("DiscordWebhook")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("one class holds the addresses and one class decides what may be said about"
                        + " a failure. A second would be a second chance to print one.")
                .isEmpty();
    }

    /**
     * Whether a piece of text appears inside a call that writes something down.
     *
     * <p>Read as statements rather than as lines. A first draft looked for the text on the same line as
     * the {@code logger.warn}, and the formatter wraps a long log call across four of them: the break
     * that logged a failure's own message sat on a line of its own and the guard never saw it.
     */
    private static boolean isLogged(String code, String leaking) {
        String packed = code.replaceAll("\\s+", "");
        String wanted = leaking.replaceAll("\\s+", "");
        for (String opening : List.of("logger.warn(", "logger.info(", "problems.accept(")) {
            int at = packed.indexOf(opening);
            while (at >= 0) {
                int ends = packed.indexOf(");", at);
                String statement = ends < 0 ? packed.substring(at) : packed.substring(at, ends);
                if (statement.contains(wanted)) {
                    return true;
                }
                at = packed.indexOf(opening, at + 1);
            }
        }
        return false;
    }
}
