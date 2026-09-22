package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every way this plugin pays a player is one that still happens.
 *
 * <p>Requirement sixty eight is a list of six, and the brief writes it out: selling a plot, a refund on
 * abandoning one, a contest place, a valid report, voting, and a tip. Six ways, wired in six files that
 * have nothing to do with each other.
 *
 * <p><b>Six wirings is six chances to lose one, and every one of them fails quietly.</b> A payout that
 * stops happening throws nothing, logs nothing and looks exactly like a server where nobody has earned
 * that way yet. The refund is the clearest case: an operator writes {@code refund-share} into a world
 * file, the world editor draws it, the price arithmetic computes it, and if the one caller went away
 * nothing would say so. That is not hypothetical arithmetic about this plugin, it is the shape three
 * earlier slices found here and fixed: a contest entry fee that was drawn everywhere and charged nowhere,
 * a level unlock written at one end and ignored at the other, a name stored and never accepted.
 *
 * <p>So the six are asked for by name. This is one of the few places a written list is right, because the
 * brief writes the list: the test is quoting a requirement rather than inventing a set.
 */
final class EveryWayAPlayerIsPaidStillPaysTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /**
     * The six ways of requirement sixty eight, each with the file that does it and the line that proves
     * it moves something rather than merely mentioning it.
     */
    private static Map<String, Map.Entry<Path, String>> everyWay() {
        Map<String, Map.Entry<Path, String>> ways = new LinkedHashMap<>();
        ways.put(
                "selling a plot",
                Map.entry(
                        MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotSales.java")),
                        "payments.payMaybeAway(seller, server, currency, price, sellerPaid ->"));
        ways.put(
                "a refund on abandoning one",
                Map.entry(
                        MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotPurchases.java")),
                        "payments.pay(seller, costs.currency(), costs.amount(), paid ->"));
        ways.put(
                "a contest place",
                Map.entry(
                        MAIN.resolve(Path.of("adapter", "inbound", "ContestSettlement.java")),
                        "give(who, amount, contest, result)"));
        ways.put(
                "a valid report",
                Map.entry(
                        MAIN.resolve(Path.of("bootstrap", "PluginModule.java")),
                        "run(online, settings.current().reportReward())"));
        ways.put(
                "voting",
                Map.entry(
                        MAIN.resolve(Path.of("adapter", "inbound", "VotePayouts.java")),
                        "rewards.earn(voter.getUniqueId())"));
        ways.put(
                "a tip",
                Map.entry(
                        MAIN.resolve(Path.of("application", "TipBuilder.java")),
                        "wallets.give(ready.plot().owner(), currency, money,"));
        return ways;
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("every one of the six ways a player is paid is still wired")
    void everywayStillPays() throws IOException {
        List<String> stopped = new ArrayList<>();

        for (Map.Entry<String, Map.Entry<Path, String>> way : everyWay().entrySet()) {
            Path file = way.getValue().getKey();
            if (!Files.exists(file)) {
                stopped.add(way.getKey() + ": " + file.getFileName() + " is gone");
                continue;
            }
            if (!codeOf(file).replaceAll("\\s+", " ").contains(way.getValue().getValue())) {
                stopped.add(way.getKey() + " no longer happens in " + file.getFileName());
            }
        }

        assertThat(stopped)
                .describedAs("a payout that stops throws nothing, logs nothing, and looks exactly like a"
                        + " server where nobody has earned that way yet")
                .isEmpty();
    }

    @Test
    @DisplayName("the refund is paid out of the share the world writes, not a number of ours")
    void therefundIsTheOperators() throws IOException {
        String buying = codeOf(MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotPurchases.java")))
                .replaceAll("\\s+", " ");

        // The setting, the editor, the arithmetic and the payment are four things in four files, and the
        // one that can go missing without anybody noticing is the payment: the other three are visible to
        // an operator who is looking at a screen, and the fourth is only visible to a player who is owed.
        assertThat(buying)
                .describedAs("the world says what a refund gives back, and a plugin that decided for"
                        + " itself would be paying a number nobody wrote")
                .contains("prices.forRefund(seller.getUniqueId(), id.world())");
        assertThat(buying.indexOf("abandon.run(seller.getUniqueId(), id)"))
                .describedAs("and what it gives back is worked out before the plot goes, because after it"
                        + " the player owns one fewer and the price of the one they gave up is the price"
                        + " of a plot they no longer have")
                .isGreaterThan(buying.indexOf("prices.forRefund(seller.getUniqueId(), id.world())"));
    }

    @Test
    @DisplayName("the list this reads is the one the brief writes")
    void thelistIsTheBriefs() {
        // Six, and the number is not ours. A seventh way to be paid is a change to requirement sixty
        // eight, which is a conversation with the owner rather than an edit to this file.
        assertThat(everyWay())
                .describedAs("selling, a refund, a contest place, a valid report, voting, a tip")
                .hasSize(6)
                .containsKeys(
                        "selling a plot",
                        "a refund on abandoning one",
                        "a contest place",
                        "a valid report",
                        "voting",
                        "a tip");
    }
}
