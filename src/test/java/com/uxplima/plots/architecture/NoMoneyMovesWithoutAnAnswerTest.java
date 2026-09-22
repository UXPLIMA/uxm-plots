package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every move of money is answered, and undoing one takes it back.
 *
 * <p>Money here moves through a callback, because the lane it moves on belongs to the currency and not to
 * the caller. The callback carries one boolean: whether it happened. <b>Six calls threw that boolean
 * away</b>, and the shape of what they were doing is what makes it matter: every one of the six was a
 * refund. They run after the player has already been charged, so the money is theirs and that line is the
 * only one that gives it back. A refund that failed left them paid up for nothing, with no message, no
 * line in the console and no way for an operator to find it but a player who happened to notice.
 *
 * <p>The second rule is worse and is why this is one guard rather than two. There was no verb for taking
 * money back off somebody who might be offline: {@code payMaybeAway} existed and nothing undid it. So the
 * two places that had to put a seller back where they were <b>paid them a second time</b>, and refunded
 * the buyer as well. A sale that fell through after payment made two prices out of nothing, and a sale can
 * be made to fall through after payment by taking the sign down while the money is in flight.
 *
 * <p>Nothing in either fix remembers a debt. A refund that cannot be made and money that cannot be taken
 * back are both written down for the operator and let go, because a second ledger of who owes what is the
 * one that disagrees with the first. That is the rule everywhere else in this plugin and it is the rule
 * here.
 */
final class NoMoneyMovesWithoutAnAnswerTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The four verbs that move money, which are the four {@code Payments} offers and no others. */
    private static final Pattern MOVES = Pattern.compile("\\.(pay|charge|payMaybeAway|chargeMaybeAway)\\(");

    /** A method of a class, indented once. */
    private static final Pattern METHOD =
            Pattern.compile("(?m)^    (?:public|private|protected)[\\w\\s<>,\\[\\]\\.]*?\\s(\\w+)\\(");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    private static List<Path> everySource() throws IOException {
        try (Stream<Path> walking = Files.walk(MAIN)) {
            return walking.filter(file -> file.toString().endsWith(".java"))
                    .sorted()
                    .toList();
        }
    }

    /** From an opening bracket to the one that closes it, stepping over string literals. */
    private static String bracketsFrom(String code, int open, char opening, char closing) {
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '"') {
                index++;
                while (index < code.length() && code.charAt(index) != '"') {
                    index += code.charAt(index) == '\\' ? 2 : 1;
                }
            } else if (character == opening) {
                depth++;
            } else if (character == closing) {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("a block beginning at " + open + " is never closed");
    }

    /** Every call to one of the four verbs, with the file and line it is on. */
    private record Move(String file, int line, String verb, String call) {}

    private static List<Move> everyMove() throws IOException {
        List<Move> moves = new ArrayList<>();
        for (Path file : everySource()) {
            String code = codeOf(file);
            Matcher moving = MOVES.matcher(code);
            while (moving.find()) {
                moves.add(new Move(
                        file.getFileName().toString(),
                        code.substring(0, moving.start()).split("\n", -1).length,
                        moving.group(1),
                        bracketsFrom(code, moving.end() - 1, '(', ')')));
            }
        }
        return moves;
    }

    @Test
    @DisplayName("nothing moves money and throws away the answer")
    void everymoveIsAnswered() throws IOException {
        List<String> deaf = new ArrayList<>();

        for (Move move : everyMove()) {
            if (move.call().replaceAll("\\s+", "").contains("->{}")) {
                deaf.add(move.file() + ":" + move.line() + " calls " + move.verb()
                        + " and does nothing with whether it happened");
            }
        }

        assertThat(deaf)
                .describedAs("every one of these is a refund, and a refund that failed leaves a player"
                        + " paid up for nothing with nowhere for anybody to read that it happened")
                .isEmpty();
    }

    @Test
    @DisplayName("putting somebody back takes the money off them")
    void puttingBackTakesBack() throws IOException {
        List<String> found = new ArrayList<>();
        List<String> paying = new ArrayList<>();

        for (Path file : everySource()) {
            String code = codeOf(file);
            Matcher method = METHOD.matcher(code);
            while (method.find()) {
                if (!"undo".equals(method.group(1))) {
                    continue;
                }
                String body = bracketsFrom(code, code.indexOf('{', method.end() - 1), '{', '}');
                found.add(file.getFileName().toString());
                if (body.contains("payMaybeAway(") || !body.contains("chargeMaybeAway(")) {
                    paying.add(file.getFileName() + ".undo pays somebody it is supposed to be taking from");
                }
            }
        }

        // Without this the check above passes on a file tree with no undo in it, which a rename would do.
        assertThat(found)
                .describedAs("a sale and a tenancy can both fall through after the money has moved, so"
                        + " both have a way to put two people back where they were")
                .hasSizeGreaterThan(1);
        assertThat(paying)
                .describedAs("undoing a payment to somebody who may be offline means taking it off them."
                        + " Written as a payment it hands them the money a second time, which with the"
                        + " buyer's refund beside it makes two prices out of nothing")
                .isEmpty();
    }

    /**
     * One method's body, with the bodies of the private methods it calls written in after it.
     *
     * <p>One level deep and no further. A sale is one thing happening across {@code buy}, {@code handOver}
     * and {@code undo}, and a rule that reads a method at a time cannot see the second payment because
     * somebody moved it one call away. <b>That is not a guess about what a writer might do: it is what the
     * fix for this very defect did.</b> Reading only {@code undo}, the break that put the defect back
     * passed this test, because the first payment is in the method above it.
     *
     * <p>Not recursive, because one level is what a refactor moves something by and a reader who follows
     * further stops being able to say what the list means.
     */
    private static String withWhatItCalls(String code, String body) {
        StringBuilder whole = new StringBuilder(body);
        Matcher method = METHOD.matcher(code);
        while (method.find()) {
            if (body.contains(method.group(1) + "(")) {
                whole.append(bracketsFrom(code, code.indexOf('{', method.end() - 1), '{', '}'));
            }
        }
        return whole.toString();
    }

    @Test
    @DisplayName("nobody who may be away is paid twice for one thing")
    void nobodyIsPaidTwice() throws IOException {
        List<String> twice = new ArrayList<>();

        for (Path file : everySource()) {
            String code = codeOf(file);
            Matcher method = METHOD.matcher(code);
            while (method.find()) {
                String body = bracketsFrom(code, code.indexOf('{', method.end() - 1), '{', '}');
                if (withWhatItCalls(code, body).split("payMaybeAway\\(", -1).length - 1 > 1) {
                    twice.add(file.getFileName() + "." + method.group(1));
                }
            }
        }

        // The general shape of the defect rather than the two places it was in. Paying an absent person
        // twice for one thing is either a mint or a typo, and the one that was there read as neither: it
        // sat under a comment saying both of them were being put back where they were.
        assertThat(twice)
                .describedAs("one thing happening pays one person once. Twice is money made out of"
                        + " nothing, and it is spelled the same as undoing a payment")
                .isEmpty();
    }

    @Test
    @DisplayName("the sweep above reads the calls it says it reads")
    void thesweepReadsRealMoves() throws IOException {
        List<Move> moves = everyMove();

        assertThat(moves)
                .describedAs("this plugin charges for plots, slots, rent, sponsored rows, shop lines and"
                        + " contest entries, and pays out tips, prizes and every refund beside them")
                .hasSizeGreaterThan(15);
        assertThat(moves.stream().map(Move::verb).distinct())
                .describedAs("and it reads all four verbs rather than the one that is easiest to match")
                .contains("pay", "charge", "payMaybeAway", "chargeMaybeAway");
    }
}
