package com.uxplima.plots.adapter.inbound.command;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.application.SellPlot;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * A plot put up for sale with no currency written is priced in the server's own money.
 *
 * <p>{@code /plot sell 100} answered "This server has no money called ." with nothing after "called". The currency
 * is optional in the command, and a blank one was looked up as a name.
 */
final class PlotSalesTest {

    private static final PlotId PLOT = PlotId.of("creative", 0, 0);
    private static final CurrencyId DIAMONDS = new CurrencyId("diamonds");

    private final SellPlot selling = Mockito.mock(SellPlot.class);
    private final Currency diamonds = Mockito.mock(Currency.class);
    private final Player seller = Mockito.mock(Player.class);
    private final UUID sellerId = UUID.randomUUID();

    @Test
    @DisplayName("no currency written is the server's first, and the sign goes up in it")
    void noCurrencyIsTheServersOwn() {
        sales(Optional.of(diamonds)).list(seller, PLOT, "100", "");

        Mockito.verify(selling).list(sellerId, PLOT, new Money(DIAMONDS, new BigDecimal("100")));
    }

    @Test
    @DisplayName("a server with no money at all puts no sign up")
    void noMoneyNoSign() {
        sales(Optional.empty()).list(seller, PLOT, "100", "");

        Mockito.verify(selling, Mockito.never()).list(Mockito.any(), Mockito.any(), Mockito.any());
    }

    private PlotSales sales(Optional<Currency> preferred) {
        Mockito.when(diamonds.id()).thenReturn(DIAMONDS);
        Mockito.when(seller.getUniqueId()).thenReturn(sellerId);
        Mockito.when(seller.locale()).thenReturn(Locale.ENGLISH);
        Mockito.when(selling.list(Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn(Mockito.mock(SellPlot.Outcome.NotClaimed.class));
        Currencies currencies = new Currencies() {
            @Override
            public Optional<Currency> find(CurrencyId id) {
                return preferred.filter(currency -> currency.id().equals(id));
            }

            @Override
            public Optional<Currency> preferred() {
                return preferred;
            }
        };
        return new PlotSales(
                selling,
                currencies,
                Mockito.mock(PlayerDirectory.class),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                Mockito.mock(Server.class),
                new DirectScheduler(),
                line -> {},
                NOPLogger.NOP_LOGGER);
    }
}
