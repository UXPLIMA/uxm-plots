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
 * Every way of buying goes through one till.
 *
 * <p>There are two ways to buy a decoration and there will be more: a command, a window, and whatever a
 * server puts on a hub next. Each of them is a place somebody could read a price, take it out of a wallet
 * and write an unlock, and each copy of that sequence is a place the order can be wrong.
 *
 * <p>The order is the whole of what makes the shop trustworthy. The money moves, and only then is the
 * unlock written; something already owned is asked about before anything is charged. Nothing in this plugin
 * can take an unlock back, so a copy that writes first cannot be undone, and a copy that charges twice is
 * the complaint that gets a plugin refunded.
 *
 * <p>So the window takes no money. It calls the till, the till does all three steps, and there is one
 * sequence on the server rather than one per button.
 *
 * <p>This is the same shape as the boards, where only the composition root may build one, and for the same
 * reason: a rule written twice is a rule with two versions, and the wrong one is the one nobody reads.
 */
final class OneTillTakesTheMoneyTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The till: the one class that may read a price, charge a wallet and write an unlock. */
    private static final Path TILL = MAIN.resolve(Path.of("adapter", "inbound", "Shop.java"));

    /** Where the ordering itself lives, which the till drives. */
    private static final Path OWNING = MAIN.resolve(Path.of("application", "WhatTheyOwn.java"));

    /** What taking money looks like. Any of these outside the till is a second till. */
    private static final List<String> TAKES_MONEY = List.of("Payments(", "currency.take(", "Currencies");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("the shop window takes no money of its own")
    void thewindowHasNoTill() throws IOException {
        String code = codeOf(MAIN.resolve(Path.of("adapter", "inbound", "gui", "ShopMenu.java")));
        List<String> found = new ArrayList<>();

        for (String call : TAKES_MONEY) {
            if (code.contains(call)) {
                found.add(call);
            }
        }

        assertThat(found)
                .describedAs("a window that charged a wallet itself would be a second copy of the order the"
                        + " whole shop turns on, and the copy that drifts is the one that gives stock away")
                .isEmpty();
        assertThat(code)
                .describedAs("it calls the till instead, which does all three steps in the one right order")
                .contains("shop.buy(shopper,");
    }

    @Test
    @DisplayName("the till is the only place outside the wallets that takes money for a decoration")
    void onlyOneTill() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(TILL) || file.equals(OWNING)) {
                    continue;
                }
                String code = codeOf(file);
                // The two calls that buy a decoration, and the outcome type, because a second buyer might
                // ignore what it was told and a second reader might never call it. Named exactly rather
                // than as any ".buy(", because a plot sale is also a purchase and is not this one.
                if (code.contains("WhatTheyOwn.Bought")
                        || code.contains("owning.buy(")
                        || code.contains("shop.buy(")
                        || code.contains("shop().buy(")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("driving a purchase anywhere but the till means somewhere else decided the"
                        + " order, and the order is the whole of what makes the shop trustworthy")
                .containsExactlyInAnyOrder("ShopMenu.java", "PlotCommand.java");
    }

    @Test
    @DisplayName("the till really does drive the purchase, so a clean pass is not a shop nobody can buy from")
    void thetillReallyBuys() throws IOException {
        assertThat(codeOf(TILL))
                .describedAs("if this went, both tests above would pass by nothing buying anything, which"
                        + " is the way a guard dies quietly")
                .contains("owning.buy(")
                .contains("charge(shopper, currency, price,");
    }
}
