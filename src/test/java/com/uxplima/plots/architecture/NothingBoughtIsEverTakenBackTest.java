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
 * What a player bought is theirs, on every plot, for good.
 *
 * <p>Three things this rests on, and each of them is one line away from being wrong.
 *
 * <p><b>An unlock is keyed by the player and never by the plot.</b> Hanging it off a plot row is the shape
 * every competitor in this market ends up with, because at the moment of writing the code the player is
 * standing on a plot and the plot is right there. Then somebody moves house and is charged again for the
 * disc they already paid for, and the support thread writes itself.
 *
 * <p><b>Nothing deletes one.</b> Not a command, not a cleanup sweep, not an abandon. An operator who stops
 * offering something takes it out of the catalogue, which stops it being sold and stops it being used, and
 * the rows stay: putting it back finds everybody who paid. Refunding somebody by deleting what they bought
 * is a shop that took the money and then took the thing.
 *
 * <p><b>The money moves before the row is written.</b> The other way round is a shop giving stock away
 * whenever a wallet is briefly unreachable, and because nothing here can take an unlock back, there is no
 * way to undo it afterwards.
 *
 * <p>Requirement seventy one: unlocked once and used anywhere, on any plot the player owns, as often as
 * they like. An unlock that knew a plot would be a purchase they have to make again.
 */
final class NothingBoughtIsEverTakenBackTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path PORT = MAIN.resolve(Path.of("application", "port", "UnlockRepository.java"));

    private static final Path STORE = MAIN.resolve(Path.of("adapter", "outbound", "store", "SqlUnlockRepository.java"));

    private static final Path OWNING = MAIN.resolve(Path.of("application", "WhatTheyOwn.java"));

    private static final Path UNLOCK = MAIN.resolve(Path.of("domain", "shop", "Unlock.java"));

    private static final Path MIGRATION = Path.of("src", "main", "resources", "db", "migration", "V15__unlocks.sql");

    /**
     * The body of {@code buy}, cut out before anything is looked for in it.
     *
     * <p>Searching the whole file is how a guard reads the wrong line. {@code mayUse} asks
     * {@code unlocks.has} too, earlier in the file, so a search over the file finds that one and reports
     * that the check comes first however the method underneath is ordered. It did.
     */
    private static String buyOf(Path file) throws IOException {
        String code = codeOf(file);
        int start = code.indexOf("public Bought buy(");
        assertThat(start)
                .describedAs("buy has been renamed or removed, and this guard now proves nothing")
                .isNotNegative();
        return code.substring(start, code.indexOf("\n    }", start));
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("an unlock knows a player and never a plot")
    void notkeyedByPlot() throws IOException {
        assertThat(codeOf(UNLOCK))
                .describedAs("hanging it off a plot is the shape every competitor ends up with, and then"
                        + " somebody moves house and pays twice for the disc they already own")
                .doesNotContain("PlotId");
        assertThat(Files.readString(MIGRATION, StandardCharsets.UTF_8))
                .describedAs("and the same one row down, where it would be just as invisible")
                .doesNotContain("world")
                .contains("player_id");
    }

    @Test
    @DisplayName("the port has no way to take one back")
    void theportCannotDelete() throws IOException {
        String code = codeOf(PORT);

        assertThat(code)
                .describedAs("a port method is a promise, and a promise to delete somebody's purchase is"
                        + " one that will eventually be kept")
                .doesNotContain("void remove")
                .doesNotContain("void forget")
                .doesNotContain("void delete");
    }

    @Test
    @DisplayName("the store writes rows and never unwrites them")
    void thestoreOnlyInserts() throws IOException {
        String code = codeOf(STORE);

        assertThat(code)
                .describedAs("a delete loses what somebody paid for and an update rewrites it")
                .doesNotContain("DELETE")
                .doesNotContain("UPDATE ");
    }

    @Test
    @DisplayName("the money moves before the row is written")
    void paidBeforeWritten() throws IOException {
        String code = buyOf(OWNING);
        int paid = code.indexOf("pay.test(price)");
        int written = code.indexOf("unlocks.save(");

        assertThat(paid)
                .describedAs("the payment has to be asked for, or this proves nothing")
                .isNotNegative();
        assertThat(written).isNotNegative();
        assertThat(paid)
                .describedAs("writing first is a shop giving stock away whenever a wallet is briefly"
                        + " unreachable, and nothing here can take an unlock back afterwards")
                .isLessThan(written);
    }

    @Test
    @DisplayName("buying something already owned is asked before anything is charged")
    void alreadyOwnedComesFirst() throws IOException {
        String code = buyOf(OWNING);

        assertThat(code.indexOf("unlocks.has(player, offer.kind(), offer.entry())"))
                .describedAs("a second press of a button that takes a second payment is the complaint that"
                        + " gets a plugin refunded, so it is the first question and not the last")
                .isLessThan(code.indexOf("pay.test(price)"));
    }

    @Test
    @DisplayName("nothing anywhere else writes or reads an unlock behind this")
    void oneWayIn() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(STORE) || file.equals(OWNING) || file.equals(PORT)) {
                    continue;
                }
                if (codeOf(file).contains("UnlockRepository")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("one use case decides what somebody owns and one store holds it. A second"
                        + " reader would be a second answer to the question the whole shop turns on.")
                .containsExactly("PluginModule.java");
    }
}
