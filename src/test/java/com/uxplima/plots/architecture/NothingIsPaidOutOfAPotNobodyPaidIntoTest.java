package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A contest entry fee is money somebody actually handed over.
 *
 * <p>Requirement sixty seven lists a contest entry fee under what costs money and requirement fifty six
 * says an entry fee builds a pot. <b>Nothing ever took one.</b> The fee was written in the contest's file,
 * drawn in the window that lists a contest, and counted into the prize pot: the pot is the fee multiplied
 * by the number of entrants and the reward ladder pays shares of it out. So the winners were paid money
 * nobody had handed over, and <b>every contest with a fee on it made the server poorer by exactly the
 * prize.</b>
 *
 * <p>Nothing looked wrong anywhere. The number was on the screen, the pot was the right size, the ladder
 * divided it correctly, and the only way to notice was to watch a balance that never went down. It is the
 * same shape as the two before it in this sweep and the most expensive of the three: <b>a question asked of
 * an answer nobody produced</b>, except that here the answer was money.
 *
 * <p>Two rules hold it. The money moves before the entry is written, and it goes back when the entry is
 * refused. Every refusal an entry can give is one the player can do nothing about, so keeping their money
 * for any of them is the plugin charging for a no.
 */
final class NothingIsPaidOutOfAPotNobodyPaidIntoTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "command", "ContestCommand.java"));

    private static final Path ROOT = MAIN.resolve(Path.of("bootstrap", "PluginModule.java"));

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
    @DisplayName("a pot that pays out is a pot somebody paid into")
    void thepotIsPaidInto() throws IOException {
        String root = codeOf(ROOT).replaceAll("\\s+", "");
        String command = codeOf(COMMAND).replaceAll("\\s+", "");

        assertThat(root)
                .describedAs("the pot is the fee times the entrants, and the ladder pays shares of it")
                .contains("potOf(");
        assertThat(command)
                .describedAs("so somewhere the fee has to be taken. Without this the winners are paid"
                        + " money nobody handed over and the server is poorer by exactly the prize")
                .contains(".charge(player,currency,fee.get()");
    }

    @Test
    @DisplayName("the money moves before the entry is written, on both ways in")
    void themoneyMovesFirst() throws IOException {
        String body = bodyOf(codeOf(COMMAND), "void enter(").replaceAll("\\s+", "");

        int fee = body.indexOf("payingTheFee(");
        assertThat(fee)
                .describedAs("a player whose entry arrived and whose money did not is a player the"
                        + " operator pays back by hand")
                .isNotNegative()
                .isLessThan(body.indexOf("handing.give("))
                .isLessThan(body.indexOf("entering.enter("));
        assertThat(body.split("payingTheFee\\(", -1).length - 1)
                .describedAs("a contest that hands out its own ground is still a contest with a fee on it,"
                        + " and the way in that forgot would be the one every entrant used")
                .isEqualTo(2);
    }

    @Test
    @DisplayName("a refused entry gives the money back")
    void arefusalGivesItBack() throws IOException {
        String command = codeOf(COMMAND);

        assertThat(bodyOf(command, "void paidFor(").replaceAll("\\s+", ""))
                .describedAs("every refusal an entry can give is one the player can do nothing about, so"
                        + " keeping their money for any of them is the plugin charging for a no")
                .contains("putTheFeeBack(player,contest)");
        assertThat(bodyOf(command, "void handedOut(").replaceAll("\\s+", "")).contains("putTheFeeBack(player,contest)");
        assertThat(bodyOf(command, "void putTheFeeBack(").replaceAll("\\s+", ""))
                .describedAs("and it really pays it back rather than saying so")
                .contains(".pay(player,currency,fee.get()");
    }

    /**
     * The fee goes back only on the way in that took it.
     *
     * <p>The refund used to sit in {@code said}, the sentence entering, joining and leaving all share. A join
     * or a leave takes no fee, so every refusal they gave paid out one nobody had paid: <b>anybody could type
     * {@code /contest leave} at a paid contest they were never in and be handed the entry fee, as often as
     * they liked.</b> The earlier version of the case above held that bug in place, because it asked for the
     * refund in {@code said}.
     *
     * <p>So this asks where every refund is called from. The two methods that give one back are called from
     * {@code enter} and from nowhere else, and only after the fee was asked for.
     */
    @Test
    @DisplayName("nothing gives back a fee that was never taken")
    void onlyWhatWasTakenGoesBack() throws IOException {
        String command = codeOf(COMMAND);
        java.util.Set<String> refunding = new java.util.TreeSet<>();
        java.util.regex.Matcher declared = java.util.regex.Pattern.compile(
                        "(?:public|private)\\s+[\\w.<>]+\\s+(\\w+)\\(")
                .matcher(command);
        while (declared.find()) {
            String name = declared.group(1);
            if (!name.equals("putTheFeeBack")
                    && bodyOf(command.substring(declared.start()), declared.group())
                            .contains("putTheFeeBack(")) {
                refunding.add(name);
            }
        }
        assertThat(refunding)
                .describedAs("a method that pays a fee back is a method the fee was taken for. One more here"
                        + " is a verb that gives money to whoever is refused by it")
                .containsExactly("handedOut", "paidFor");

        String enter = bodyOf(command, "void enter(").replaceAll("\\s+", "");
        for (String name : refunding) {
            long calls = java.util.regex.Pattern.compile("\\b" + name + "\\(")
                    .matcher(command)
                    .results()
                    .count();
            assertThat(calls)
                    .describedAs("%s is declared once and called once, from enter, where the fee was taken", name)
                    .isEqualTo(2);
            assertThat(enter.indexOf(name + "("))
                    .describedAs("%s is called from enter, after the fee was asked for", name)
                    .isGreaterThan(enter.indexOf("payingTheFee("));
        }
        assertThat(bodyOf(command, "void said(").replaceAll("\\s+", ""))
                .describedAs("the sentence every verb shares moves no money. Joining and leaving take no fee")
                .doesNotContain("putTheFeeBack(")
                .doesNotContain("paidFor(");
    }

    /**
     * A team divides a share of the pot, and nobody behind it takes the whole of it.
     *
     * <p>The settlement paid every member of a place, which is right for the ladder's own money and the rule
     * this class describes. It paid each of them the whole pot share as well, so a team of four placed first
     * on half the pot was paid twice the pot. {@code PotTest} holds the arithmetic and this holds that the
     * settlement asks for it.
     */
    @Test
    @DisplayName("a pot share is divided among the people behind the place")
    void ateamDividesTheShare() throws IOException {
        Path settlement = MAIN.resolve(Path.of("adapter", "inbound", "ContestSettlement.java"));
        String body = bodyOf(codeOf(settlement), "void payOne(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("every member of a team is paid, so each takes their part of the share and not all of it")
                .contains("pot.shareOf(whole.currency(),rung.potShare(),result.paid().size())");
    }

    @Test
    @DisplayName("a contest with no fee never touches a wallet")
    void nofeeIsNoPayment() throws IOException {
        String body = bodyOf(codeOf(COMMAND), "void payingTheFee(").replaceAll("\\s+", "");

        assertThat(body.indexOf("fee.isEmpty()"))
                .describedAs("most contests are free. One that asked a wallet anyway would refuse every"
                        + " entrant on a server with no economy at all")
                .isNotNegative()
                .isLessThan(body.indexOf("currencies.find("));
    }
}
