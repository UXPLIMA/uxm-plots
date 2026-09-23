package com.uxplima.plots.adapter.outbound.currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.entity.Player;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.condition.Wallet;
import com.uxplima.uxmlib.hook.economy.EconomyBridge;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/**
 * A currency backed by Treasury, which is requirement sixty six's fifth backing.
 *
 * <p>The mechanism is the library's Treasury wallet; this is the plot plugin's side: the named Treasury
 * currency, the player found from an id, and the two answers about where the money may move. A Treasury
 * balance cannot be reached for an absent player and waits on its economy for every answer, so it is neither
 * paid offline nor moved on a region's thread.
 */
final class TreasuryCurrencyTest {

    private static final CurrencyId ID = new CurrencyId("treasury");

    private final Map<UUID, Double> balances = new HashMap<>();
    private final List<String> asked = new ArrayList<>();

    /** A Treasury economy that holds balances, refuses a take it cannot cover, and notes which currency it was asked about. */
    private final Wallet economy = new Wallet() {
        @Override
        public double balance(@Nullable Player who, String currency) {
            asked.add(currency);
            return who == null ? 0.0d : balances.getOrDefault(who.getUniqueId(), 0.0d);
        }

        @Override
        public boolean withdraw(@Nullable Player who, String currency, double amount) {
            asked.add(currency);
            if (who == null || balances.getOrDefault(who.getUniqueId(), 0.0d) < amount) {
                return false;
            }
            balances.merge(who.getUniqueId(), -amount, Double::sum);
            return true;
        }

        @Override
        public boolean deposit(@Nullable Player who, String currency, double amount) {
            asked.add(currency);
            if (who == null) {
                return false;
            }
            balances.merge(who.getUniqueId(), amount, Double::sum);
            return true;
        }
    };

    private ServerMock server;
    private PlayerMock player;
    private TreasuryCurrency gems;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        gems = new TreasuryCurrency(ID, economy, server, "gems");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("reads, takes and gives in the Treasury currency the file names")
    void movesInTheNamedCurrency() {
        balances.put(player.getUniqueId(), 50.0d);

        assertThat(gems.balanceOf(player.getUniqueId())).isEqualTo(new Money(ID, BigDecimal.valueOf(50.0d)));
        assertThat(gems.take(player.getUniqueId(), new Money(ID, BigDecimal.valueOf(20))))
                .isTrue();
        assertThat(gems.give(player.getUniqueId(), new Money(ID, BigDecimal.valueOf(5))))
                .isTrue();
        assertThat(balances.get(player.getUniqueId())).isEqualTo(35.0d);
        assertThat(asked)
                .describedAs("every call names the Treasury currency this spends")
                .containsOnly("gems");
    }

    @Test
    @DisplayName("refuses a take the balance cannot cover, and moves nothing")
    void refusesWhatItCannotCover() {
        balances.put(player.getUniqueId(), 10.0d);

        assertThat(gems.take(player.getUniqueId(), new Money(ID, BigDecimal.valueOf(20))))
                .isFalse();
        assertThat(balances.get(player.getUniqueId())).isEqualTo(10.0d);
    }

    @Test
    @DisplayName("a player in debt reads nothing to spend, rather than throwing out of the read")
    void aDebtReadsAsNothing() {
        balances.put(player.getUniqueId(), -40.0d);

        assertThat(gems.balanceOf(player.getUniqueId())).isEqualTo(Money.zero(ID));
    }

    @Test
    @DisplayName("an absent player reads nothing and is neither charged nor paid")
    void anAbsentPlayerIsNotReached() {
        UUID away = UUID.randomUUID();

        assertThat(gems.balanceOf(away)).isEqualTo(Money.zero(ID));
        assertThat(gems.take(away, new Money(ID, BigDecimal.ONE))).isFalse();
        assertThat(gems.give(away, new Money(ID, BigDecimal.ONE))).isFalse();
        assertThat(asked)
                .describedAs("Treasury is asked about a player, so nobody here is nothing to ask")
                .isEmpty();
    }

    @Test
    @DisplayName("it is not paid offline and does not live in the player, the one currency where the two part")
    void theTwoAnswersPart() {
        assertThat(gems.paysOffline()).isFalse();
        assertThat(gems.livesInThePlayer())
                .describedAs("it waits on its economy for every answer, so it must never move on a region's thread")
                .isFalse();
    }

    @Test
    @DisplayName("a treasury currency on a server without Treasury is not ready, and says why once")
    void noTreasuryNoCurrency(@TempDir Path folder) throws IOException {
        Path file = folder.resolve(CurrencyFiles.FILE);
        Files.writeString(
                file,
                "currencies { treasury { type = \"treasury\", order = 10, enabled = true } }\n",
                StandardCharsets.UTF_8);
        List<String> problems = new ArrayList<>();

        CurrencyFiles files = new CurrencyFiles(
                file, server, mock(EconomyBridge.class), (who, text) -> text, line -> {}, problems::add);
        files.reload();

        assertThat(files.find(ID))
                .hasValueSatisfying(found -> assertThat(found.isReady()).isFalse());
        assertThat(problems).anyMatch(problem -> problem.contains("no Treasury economy is installed"));
    }
}
