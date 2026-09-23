package com.uxplima.plots.adapter.inbound.listener;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.event.player.PlayerJoinEvent;

import net.kyori.adventure.text.Component;

import com.uxplima.plots.adapter.inbound.Payments;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.OwedRewards;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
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
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * A winner who was away when their contest closed is paid when they join, told why, and paid once.
 *
 * <p>The prize used to be logged as unpayable and dropped: an item currency cannot reach a player who is away, and
 * a contest closes at an hour nobody picks.
 */
final class OwedRewardsListenerTest {

    private static final CurrencyId DIAMONDS = new CurrencyId("diamonds");

    private final List<OwedRewards.Owed> waiting = new ArrayList<>();
    private final List<Money> given = new ArrayList<>();

    private PlayerMock winner;
    private OwedRewardsListener listener;
    private boolean accepts = true;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        winner = server.addPlayer();
        Currency diamonds = Mockito.mock(Currency.class);
        Mockito.when(diamonds.isReady()).thenReturn(true);
        Mockito.when(diamonds.give(Mockito.any(), Mockito.any())).thenAnswer(asked -> {
            given.add(asked.getArgument(1));
            return accepts;
        });
        Currencies currencies = new Currencies() {
            @Override
            public Optional<Currency> find(CurrencyId id) {
                return DIAMONDS.equals(id) ? Optional.of(diamonds) : Optional.empty();
            }

            @Override
            public Optional<Currency> preferred() {
                return Optional.of(diamonds);
            }
        };
        OwedRewards owed = new OwedRewards() {
            @Override
            public void owe(Owed prize) {
                waiting.add(prize);
            }

            @Override
            public List<Owed> takeAll(UUID player) {
                List<Owed> theirs = waiting.stream()
                        .filter(prize -> prize.player().equals(player))
                        .toList();
                waiting.removeAll(theirs);
                return theirs;
            }
        };
        listener = new OwedRewardsListener(
                owed,
                currencies,
                new Payments(new DirectScheduler()),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                id -> "The Build Off",
                NOPLogger.NOP_LOGGER);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an owed prize is paid on join, the winner is told what it was for, and it is not owed any more")
    void anOwedPrizeIsPaidOnJoin() {
        Money prize = new Money(DIAMONDS, BigDecimal.valueOf(32));
        waiting.add(new OwedRewards.Owed(winner.getUniqueId(), prize, "build-off", 1));

        listener.onJoin(new PlayerJoinEvent(winner, Component.empty()));

        assertThat(given).containsExactly(prize);
        assertThat(waiting).isEmpty();
        assertThat(String.valueOf(winner.nextMessage()))
                .contains("The Build Off")
                .contains("32.00 diamonds")
                // A place is a number and reads as one: "for coming 1" was the first way this line was written.
                .contains("place <value>1");
    }

    @Test
    @DisplayName("a prize the currency refuses to hand over is owed again for the next join, not lost")
    void aRefusedPrizeIsOwedAgain() {
        accepts = false;
        OwedRewards.Owed owedPrize =
                new OwedRewards.Owed(winner.getUniqueId(), new Money(DIAMONDS, BigDecimal.ONE), "build-off", 2);
        waiting.add(owedPrize);

        listener.onJoin(new PlayerJoinEvent(winner, Component.empty()));

        assertThat(waiting).containsExactly(owedPrize);
    }
}
