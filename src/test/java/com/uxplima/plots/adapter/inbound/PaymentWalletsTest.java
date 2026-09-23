package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.testing.DirectScheduler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * The wallets a use case pays through reach a player who is away only with money that is not in their pockets.
 *
 * <p>A use case knows people by id, and half of them are offline when a contest settles or a rent falls due. A
 * database balance reaches them anyway. Diamonds or experience cannot, because they are in an inventory nobody has
 * loaded, so a movement for an absent player in such a currency is answered no and nothing is touched.
 */
final class PaymentWalletsTest {

    private static final Money TEN = new Money(new CurrencyId("coins"), BigDecimal.TEN);

    private final UUID away = UUID.randomUUID();
    private final Server server = Mockito.mock(Server.class);
    private final PaymentWallets wallets = new PaymentWallets(new Payments(new DirectScheduler()), server);

    @Test
    @DisplayName("a balance that pays offline is taken from, paid into and read for a player who is away")
    void aBankReachesThemAnyway() {
        Currency bank = currency(true);
        List<Object> said = new ArrayList<>();

        wallets.take(away, bank, TEN, said::add);
        wallets.give(away, bank, TEN, said::add);
        wallets.balance(away, bank, said::add);

        assertThat(said).containsExactly(true, true, TEN);
        Mockito.verify(bank).take(away, TEN);
        Mockito.verify(bank).give(away, TEN);
    }

    @Test
    @DisplayName("money in an absent player's pockets is not reached, and the answer is no")
    void pocketsAreNotReached() {
        Currency diamonds = currency(false);
        Mockito.when(server.getPlayer(away)).thenReturn(null);
        List<Object> said = new ArrayList<>();

        wallets.take(away, diamonds, TEN, said::add);
        wallets.give(away, diamonds, TEN, said::add);

        assertThat(said).containsExactly(false, false);
        Mockito.verify(diamonds, Mockito.never()).take(Mockito.any(), Mockito.any());
        Mockito.verify(diamonds, Mockito.never()).give(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("money in the pockets of a player who is here moves on their own lane")
    void pocketsOfSomebodyHere() {
        Currency diamonds = currency(false);
        Player here = Mockito.mock(Player.class);
        Mockito.when(here.getUniqueId()).thenReturn(away);
        Mockito.when(server.getPlayer(away)).thenReturn(here);
        List<Object> said = new ArrayList<>();

        wallets.take(away, diamonds, TEN, said::add);

        assertThat(said).containsExactly(true);
        Mockito.verify(diamonds).take(away, TEN);
    }

    private static Currency currency(boolean paysOffline) {
        Currency currency = Mockito.mock(Currency.class);
        Mockito.when(currency.paysOffline()).thenReturn(paysOffline);
        Mockito.when(currency.livesInThePlayer()).thenReturn(!paysOffline);
        Mockito.when(currency.take(Mockito.any(), Mockito.any())).thenReturn(true);
        Mockito.when(currency.give(Mockito.any(), Mockito.any())).thenReturn(true);
        Mockito.when(currency.balanceOf(Mockito.any())).thenReturn(TEN);
        return currency;
    }
}
