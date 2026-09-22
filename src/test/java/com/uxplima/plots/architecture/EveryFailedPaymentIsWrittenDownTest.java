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
 * Every payment that can fail says so to somebody who can put it right.
 *
 * <p>A payment that fails after the plugin has already decided who is owed what is money nobody can
 * account for: a refund that did not go back, a prize that was not paid. The player can do nothing about
 * it. The operator can, if they are told who, how much, and why.
 *
 * <p>Most of the plugin did that, and three places did not. The contest fee told the player it was stuck
 * and wrote nothing, and a currency gone between the charge and the refund dropped the refund without a
 * word. The buyer of a plot and the tenant of one, refunded because the seller or the owner could not be
 * paid, were told the money was stuck and nobody else was told anything.
 *
 * <p>So every call that pays a player carries, in its own answer, a line for the console.
 */
final class EveryFailedPaymentIsWrittenDownTest {

    private static final Path INBOUND = Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound");

    private static final String CALL = ".pay(";

    /** One arm of a switch over an answer that means money is owed and held nowhere. */
    private static final java.util.regex.Pattern STUCK_ARM =
            java.util.regex.Pattern.compile("case\\s+[\\w.]+\\.Stuck\\s+\\w+\\s*->");

    private static final java.util.regex.Pattern WRITES =
            java.util.regex.Pattern.compile("logger\\.warn\\(\\s*\"event=");

    @Test
    @DisplayName("every payment to a player writes a line for the operator when it fails")
    void everyFailureIsWritten() throws IOException {
        List<String> silent = new ArrayList<>();
        int seen = 0;
        try (Stream<Path> files = Files.walk(INBOUND)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file, StandardCharsets.UTF_8)
                        .replaceAll("(?s)/\\*.*?\\*/", "")
                        .replaceAll("//[^\\n]*", "");
                for (int at = code.indexOf(CALL); at >= 0; at = code.indexOf(CALL, at + 1)) {
                    seen++;
                    String arguments = argumentsAt(code, at + CALL.length() - 1);
                    if (!writes(arguments) && !(arguments.contains("stuck(") && writes(stuckIn(code)))) {
                        silent.add(file.getFileName() + " line " + lineOf(code, at));
                    }
                }
            }
        }

        assertThat(seen)
                .describedAs("no payment was found, which is a scan that stopped matching")
                .isGreaterThanOrEqualTo(8);
        assertThat(silent)
                .describedAs("a payment whose failure reaches nobody who can repay it by hand. Write a line with"
                        + " the player, the amount and the reason in its answer")
                .isEmpty();
    }

    /**
     * A use case that could not put money back says so as its own answer, and the answer is written down.
     *
     * <p>The tip moves money through a port rather than through a payment call, so the case above never
     * sees it. It answered put back whatever the refund said, on the word that the wallet reported a second
     * failure, and the wallet reports nothing. It answers stuck now, and whoever says that answer to the
     * player writes the line.
     */
    @Test
    @DisplayName("every answer that says money is stuck writes a line where it is said")
    void everyStuckAnswerIsWritten() throws IOException {
        List<String> silent = new ArrayList<>();
        int seen = 0;
        try (Stream<Path> files = Files.walk(INBOUND)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file, StandardCharsets.UTF_8)
                        .replaceAll("(?s)/\\*.*?\\*/", "")
                        .replaceAll("//[^\\n]*", "");
                java.util.regex.Matcher arm = STUCK_ARM.matcher(code);
                while (arm.find()) {
                    seen++;
                    int next = code.indexOf("case ", arm.end());
                    String body = code.substring(arm.end(), next < 0 ? code.length() : next);
                    if (!writes(body)) {
                        silent.add(file.getFileName() + " line " + lineOf(code, arm.start()));
                    }
                }
            }
        }

        assertThat(seen)
                .describedAs("no stuck answer is said anywhere, which is a scan that stopped matching")
                .isPositive();
        assertThat(silent)
                .describedAs("money a player is owed and a reply that only tells the player. Write the line")
                .isEmpty();
    }

    /** Whether the text writes an event line, however the formatter wrapped the call. */
    private static boolean writes(String code) {
        return WRITES.matcher(code).find();
    }

    /**
     * The body of the helper a refund hands its failure to, or nothing when the file has none.
     *
     * <p>A helper is allowed only because it is read here too. Otherwise the way past this guard is to
     * call a method named stuck that writes nothing.
     */
    private static String stuckIn(String code) {
        int at = code.indexOf("private void stuck(");
        if (at < 0) {
            return "";
        }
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
        return "";
    }

    /** The text between the parenthesis at {@code open} and the one that closes it. */
    private static String argumentsAt(String code, int open) {
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '(') {
                depth++;
            } else if (character == ')') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("a call with no closing parenthesis at " + open);
    }

    private static int lineOf(String code, int at) {
        return (int) code.substring(0, at).chars().filter(c -> c == '\n').count() + 1;
    }
}
