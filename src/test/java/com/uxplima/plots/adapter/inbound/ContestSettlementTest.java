package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.adapter.outbound.contest.RewardLadder;
import com.uxplima.plots.application.SettleContest;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestResult;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.Pot;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * A settlement that stumbles on one step still pays everybody it owes.
 *
 * <p>Its result is written before it starts, so a contest is never settled twice, and whatever a settlement
 * does not reach is never reached. A webhook that threw while the winner was announced stopped the sweep
 * before anybody was paid, and nothing would ever pay them.
 */
final class ContestSettlementTest {

    private static final Instant CLOSED = Instant.parse("2026-10-07T06:00:00Z");
    private static final CurrencyId COINS = new CurrencyId("coins");

    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final List<UUID> paid = new ArrayList<>();
    private final List<String> after = new ArrayList<>();
    private final List<com.uxplima.plots.application.port.OwedRewards.Owed> owed = new ArrayList<>();

    /** Whether the currency reaches a winner who is away. The item currency this plugin ships does not. */
    private boolean paysOffline = true;

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an announcement that throws still leaves every place paid and the ground handed back")
    void aFailedAnnouncementPaysEverybody() {
        settlement((contest, results) -> after.add("archived"), (contest, result) -> {
                    throw new IllegalStateException("the webhook address is not a web address");
                })
                .sweep();

        assertThat(paid)
                .describedAs("both places, although the first announcement threw")
                .containsExactly(first, second);
        assertThat(after).containsExactly("archived", "ground", "forgotten");
    }

    @Test
    @DisplayName("an archive that throws still leaves every place paid")
    void aFailedArchivePaysEverybody() {
        settlement(
                        (contest, results) -> {
                            throw new IllegalStateException("the disk is full");
                        },
                        (contest, result) -> {})
                .sweep();

        assertThat(paid).containsExactly(first, second);
        assertThat(after).containsExactly("ground", "forgotten");
    }

    private ContestSettlement settlement(
            java.util.function.BiConsumer<ContestSpec, List<ContestResult>> archiving,
            java.util.function.BiConsumer<ContestSpec, ContestResult> announcing) {
        return settlement(archiving, announcing, List.of(place(1, first), place(2, second)));
    }

    private ContestSettlement settlement(
            java.util.function.BiConsumer<ContestSpec, List<ContestResult>> archiving,
            java.util.function.BiConsumer<ContestSpec, ContestResult> announcing,
            List<ContestResult> places) {
        ContestSpec contest = Mockito.mock(ContestSpec.class);
        Mockito.when(contest.id()).thenReturn("build-off");
        Mockito.when(contest.name()).thenReturn("The Build Off");
        ContestFiles files = Mockito.mock(ContestFiles.class);
        Mockito.when(files.all()).thenReturn(List.of(contest));
        SettleContest settling = Mockito.mock(SettleContest.class);
        Mockito.when(settling.run(contest)).thenReturn(new SettleContest.Outcome.Settled(places));
        Money ten = new Money(COINS, BigDecimal.TEN);
        RewardLadder ladder =
                new RewardLadder(List.of(new RewardLadder.Place(1, 2, List.of(ten), 0.0d, List.of(), List.of())));
        return new ContestSettlement(
                settling,
                files,
                id -> ladder,
                id -> Pot.EMPTY,
                currencies(),
                new Payments(new DirectScheduler()),
                Mockito.mock(Effects.class),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                server,
                new DirectScheduler(),
                (winner, place) -> {},
                archiving,
                over -> after.add("ground"),
                over -> after.add("forgotten"),
                announcing,
                new com.uxplima.plots.application.port.OwedRewards() {
                    @Override
                    public void owe(Owed prize) {
                        owed.add(prize);
                    }

                    @Override
                    public List<Owed> takeAll(UUID player) {
                        return List.of();
                    }
                },
                NOPLogger.NOP_LOGGER);
    }

    @Test
    @DisplayName("a winner who is away when the contest closes is owed their prize, not left without it")
    void anAwayWinnerIsOwed() {
        paysOffline = false;

        settlement((contest, places) -> {}, (contest, result) -> {}).sweep();

        assertThat(paid)
                .describedAs("nobody is online, and the currency lives inside a player")
                .isEmpty();
        assertThat(owed)
                .describedAs("both places were logged as unpayable and gone; they are owed until each winner joins")
                .extracting(com.uxplima.plots.application.port.OwedRewards.Owed::player)
                .containsExactlyInAnyOrder(first, second);
        assertThat(owed).allSatisfy(prize -> assertThat(prize.contest()).isEqualTo("build-off"));
    }

    @Test
    @DisplayName("a winner who is here is told what their place paid them, not only that they placed")
    void anOnlineWinnerIsToldThePrize() {
        org.mockbukkit.mockbukkit.entity.PlayerMock winner = server.addPlayer();

        settlement((contest, places) -> {}, (contest, result) -> {}, List.of(place(1, winner.getUniqueId())))
                .sweep();

        List<String> said = new ArrayList<>();
        for (String line = winner.nextMessage(); line != null; line = winner.nextMessage()) {
            said.add(line);
        }
        assertThat(said)
                .anySatisfy(line -> assertThat(line)
                        .contains("Your prize for place")
                        .contains("The Build Off")
                        .contains("10.00 coins"));
    }

    private ContestResult place(int place, UUID builder) {
        return new ContestResult(
                "build-off", place, PlotId.of("creative", place, 0), Set.of(builder), null, 4.5d, 12, CLOSED);
    }

    private Currencies currencies() {
        Currency coins = Mockito.mock(Currency.class);
        Mockito.when(coins.isReady()).thenReturn(true);
        Mockito.when(coins.paysOffline()).thenReturn(paysOffline);
        Mockito.when(coins.give(Mockito.any(), Mockito.any())).thenAnswer(asked -> paid.add(asked.getArgument(0)));
        return new Currencies() {
            @Override
            public Optional<Currency> find(CurrencyId id) {
                return Optional.of(coins);
            }

            @Override
            public Optional<Currency> preferred() {
                return Optional.of(coins);
            }
        };
    }
}
