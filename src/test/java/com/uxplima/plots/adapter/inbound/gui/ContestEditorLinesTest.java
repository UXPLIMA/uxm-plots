package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.contest.Judging;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What the contest editor accepts from a typed line, and what it writes for it.
 *
 * <p>A button may only write a file the reader will still accept. These are the two typed buttons where
 * that takes more than a length check: a fee is two lines of the file that mean nothing apart, and a jury
 * node may be emptied only while the contest still has a jury without it.
 */
final class ContestEditorLinesTest {

    private static final Judging PUBLIC_ONLY =
            new Judging(1.0d, 0.0d, Duration.ofSeconds(60L), "", Set.of(), List.of());

    private static final Judging JURY_BY_NODE =
            new Judging(0.5d, 0.5d, Duration.ofSeconds(60L), "contest.judge", Set.of(), List.of());

    private static final Judging JURY_BY_NAME =
            new Judging(0.5d, 0.5d, Duration.ofSeconds(60L), "contest.judge", Set.of(UUID.randomUUID()), List.of());

    @Test
    @DisplayName("a fee is an amount and a currency, written as the file speaks it")
    void aFeeIsAnAmountAndACurrency() {
        assertThat(ContestEditor.acceptFee("  32   Diamonds ")).hasValue("32 diamonds");
        assertThat(ContestEditor.acceptFee("2.50 coins")).hasValue("2.50 coins");
    }

    @Test
    @DisplayName("nothing and zero are both free, whatever currency was typed beside the zero")
    void nothingIsFree() {
        assertThat(ContestEditor.acceptFee("")).hasValue("0");
        assertThat(ContestEditor.acceptFee("0")).hasValue("0");
        assertThat(ContestEditor.acceptFee("0.00 diamonds")).hasValue("0");
    }

    @Test
    @DisplayName("a fee the reader would read as free is refused rather than written")
    void aFeeThatReadsAsFreeIsRefused() {
        assertThat(ContestEditor.acceptFee("32"))
                .describedAs("an amount with no currency is a fee the reader drops, so the contest is free")
                .isEmpty();
        assertThat(ContestEditor.acceptFee("32,5 diamonds")).isEmpty();
        assertThat(ContestEditor.acceptFee("-5 diamonds")).isEmpty();
        assertThat(ContestEditor.acceptFee("32 dia monds")).isEmpty();
    }

    @Test
    @DisplayName("a free contest writes the amount and leaves the currency the operator already had")
    void aFreeContestKeepsItsCurrency() {
        assertThat(ContestEditor.feeLines("0")).isEqualTo(Map.of(List.of("entry-fee", "amount"), 0.0d));
        assertThat(ContestEditor.feeLines("32 diamonds"))
                .isEqualTo(Map.of(List.of("entry-fee", "amount"), 32.0d, List.of("entry-fee", "currency"), "diamonds"));
    }

    @Test
    @DisplayName("a jury node is one word")
    void aNodeIsOneWord() {
        assertThat(ContestEditor.acceptNode(" contest.judge ", Optional.of(PUBLIC_ONLY)))
                .hasValue("contest.judge");
        assertThat(ContestEditor.acceptNode("contest judge", Optional.of(PUBLIC_ONLY)))
                .isEmpty();
    }

    @Test
    @DisplayName("the node empties only while the contest still has a jury without it")
    void theNodeEmptiesOnlyWhereItMay() {
        assertThat(ContestEditor.acceptNode("", Optional.of(PUBLIC_ONLY)))
                .describedAs("a jury worth nothing needs no judges")
                .hasValue("");
        assertThat(ContestEditor.acceptNode("", Optional.of(JURY_BY_NAME)))
                .describedAs("judges named one by one are still a jury")
                .hasValue("");
        assertThat(ContestEditor.acceptNode("", Optional.of(JURY_BY_NODE)))
                .describedAs("a jury worth half the score and nobody on it is a contest the reader refuses")
                .isEmpty();
        assertThat(ContestEditor.acceptNode("", Optional.empty()))
                .describedAs("a contest whose file went is not one to write into")
                .isEmpty();
    }
}
