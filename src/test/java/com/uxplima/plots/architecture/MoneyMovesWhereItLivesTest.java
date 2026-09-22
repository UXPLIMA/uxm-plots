package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Money is moved and read on the thread it lives on, which {@code Payments} decides.
 *
 * <p>Two of the four currencies live inside a player: an item in the inventory, experience on the player.
 * On Folia they are read and written only by the region ticking that player. {@code Payments} chooses the
 * lane from the currency, and everything that moves money was meant to go through it. Three places did not:
 * the tip took the visitor's diamonds and gave them to the owner on the async lane, two players who may be
 * two regions; the sponsored row refunded a buyer from inside a callback that runs on the async lane; and
 * the effect runner paid a [give-money] line on whatever thread asked.
 *
 * <p>A direct movement is allowed only where the file itself shows why it is safe, and each allowance is
 * checked against that reason rather than taken on trust. A use case that moves money says what moves, in
 * what order, through {@code Wallets}, and the adapter behind it is {@code Payments}.
 */
final class MoneyMovesWhereItLivesTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The currencies themselves, which are what moving money is. */
    private static final Path CURRENCIES = MAIN.resolve(Path.of("adapter", "outbound", "currency"));

    /** What moving or reading money on a currency directly looks like. */
    private static final List<String> DIRECT =
            List.of("currency.take(", "currency.give(", "Currency::take", "Currency::give", ".balanceOf(");

    /**
     * The files that may move money directly, and the line in each that shows it is on the right thread.
     *
     * <p>Payments is the seam. The settlement pays a winner who is away only in a currency that pays
     * offline, which lives in a database and belongs on the async lane. The effect runner runs its lines on
     * the player's own lane, and its wallet is only ever called from there.
     */
    private static final Map<String, String> ALLOWED = Map.of(
            "Payments.java", "currency.paysOffline()",
            "ContestSettlement.java", "if (!currency.paysOffline())",
            "Effects.java", "server.isOwnedByCurrentRegion(player)");

    @Test
    @DisplayName("nothing outside the seam moves or reads money directly")
    void nothingElseMovesMoney() throws IOException {
        List<String> direct = new ArrayList<>();
        for (Path file : sources()) {
            if (file.startsWith(CURRENCIES)
                    || ALLOWED.containsKey(file.getFileName().toString())) {
                continue;
            }
            String code = codeOf(file);
            for (String call : DIRECT) {
                if (code.contains(call)) {
                    direct.add(file.getFileName() + " calls " + call);
                }
            }
        }

        assertThat(direct)
                .describedAs("money moved on the thread that happened to ask is money moved off its region on"
                        + " Folia, whenever it is an item or experience. Go through Payments, or through"
                        + " Wallets from a use case.")
                .isEmpty();
    }

    @Test
    @DisplayName("every allowance still shows the line that makes it safe")
    void everyAllowanceShowsItsReason() throws IOException {
        List<String> unexplained = new ArrayList<>();
        for (Path file : sources()) {
            String reason = ALLOWED.get(file.getFileName().toString());
            if (reason != null && !codeOf(file).contains(reason)) {
                unexplained.add(file.getFileName() + " no longer shows " + reason);
            }
        }
        List<String> found = sources().stream()
                .map(file -> file.getFileName().toString())
                .filter(ALLOWED::containsKey)
                .toList();

        assertThat(found)
                .describedAs("an allowance for a file that is gone excuses whatever takes its name next")
                .containsExactlyInAnyOrderElementsOf(ALLOWED.keySet());
        assertThat(unexplained)
                .describedAs("the reason a direct movement was allowed is gone, so the allowance is too")
                .isEmpty();
    }

    private static List<Path> sources() throws IOException {
        try (Stream<Path> files = Files.walk(MAIN)) {
            return files.filter(path -> path.toString().endsWith(".java")).toList();
        }
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }
}
