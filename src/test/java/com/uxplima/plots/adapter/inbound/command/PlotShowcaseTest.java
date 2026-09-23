package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.application.FeaturePlots;
import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.application.port.FeaturedRepository;
import com.uxplima.plots.application.port.PlotCards;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.Featured;
import com.uxplima.plots.domain.gallery.Showcase;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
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
 * A place in the sponsored row is bought by the build's owner, and nobody is charged for one they cannot have.
 *
 * <p>Anybody standing anywhere could pay to sponsor the square under their feet: an unclaimed one, which the
 * gallery has no card for and so never draws, or somebody else's build, which went on show without its owner
 * asking. And a build already in the row was charged and refunded, where a refund is a second payment that can
 * fail. Each of those is now refused before any money moves. Staff pin without paying and without owning.
 */
final class PlotShowcaseTest {

    private static final PlotWorldSpec SPEC = Worlds.of("creative");
    private static final CurrencyId COINS = new CurrencyId("coins");
    private static final Instant NOW = Instant.parse("2026-09-23T12:00:00Z");

    private final UUID buyerId = UUID.randomUUID();
    private final List<Featured> rows = new ArrayList<>();
    private final Purse purse = new Purse();

    private World creative;
    private Player buyer;
    private PlotShowcase showcase;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        creative = server.addSimpleWorld("creative");
        buyer = Mockito.mock(Player.class);
        Mockito.when(buyer.getUniqueId()).thenReturn(buyerId);
        Mockito.when(buyer.locale()).thenReturn(Locale.ENGLISH);
        PlotRepository plots = Mockito.mock(PlotRepository.class);
        Mockito.when(plots.find(Mockito.any())).thenReturn(Optional.empty());
        Mockito.when(plots.find(theirs())).thenReturn(Optional.of(Plot.claimedBy(theirs(), buyerId, Instant.EPOCH)));
        Mockito.when(plots.find(somebodyElses()))
                .thenReturn(Optional.of(Plot.claimedBy(somebodyElses(), UUID.randomUUID(), Instant.EPOCH)));
        FeaturedRepository store = new FeaturedRepository() {
            @Override
            public List<Featured> all() {
                return List.copyOf(rows);
            }

            @Override
            public void put(Featured featured) {
                rows.add(featured);
            }

            @Override
            public void take(PlotId plot, Showcase row) {
                rows.removeIf(one -> one.plot().equals(plot) && one.row() == row);
            }
        };
        FeaturePlots.Rules rules =
                new FeaturePlots.Rules(3, 3, Duration.ofDays(1), new Money(COINS, BigDecimal.valueOf(50)));
        showcase = new PlotShowcase(
                new FeaturePlots(store, Mockito.mock(PlotCards.class), () -> rules, Clock.fixed(NOW, ZoneOffset.UTC)),
                new PlotLocations(worlds()),
                plots,
                new Currencies() {
                    @Override
                    public Optional<Currency> find(CurrencyId id) {
                        return COINS.equals(id) ? Optional.of(purse) : Optional.empty();
                    }

                    @Override
                    public Optional<Currency> preferred() {
                        return Optional.of(purse);
                    }
                },
                () -> rules,
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                NOPLogger.NOP_LOGGER);
        purse.balance = BigDecimal.valueOf(200);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an owner standing in their build pays once and the build is in the row")
    void anOwnerSponsorsTheirOwn() {
        standIn(theirs());

        showcase.sponsor(buyer);

        assertThat(purse.balance).isEqualByComparingTo("150");
        assertThat(rows).singleElement().satisfies(one -> {
            assertThat(one.plot()).isEqualTo(theirs());
            assertThat(one.row()).isEqualTo(Showcase.SPONSORED);
        });
    }

    @Test
    @DisplayName("somebody else's build and an unclaimed square are refused, and nobody is charged")
    void onlyTheirOwn() {
        standIn(somebodyElses());
        showcase.sponsor(buyer);
        standIn(unclaimed());
        showcase.sponsor(buyer);

        assertThat(purse.takes).isZero();
        assertThat(rows).isEmpty();
    }

    @Test
    @DisplayName("a build already in the row is refused before the charge, so no refund is ever needed")
    void alreadyThereIsNotChargedAgain() {
        standIn(theirs());
        showcase.sponsor(buyer);

        showcase.sponsor(buyer);

        assertThat(purse.takes).describedAs("the second sponsor took nothing").isOne();
        assertThat(purse.balance).isEqualByComparingTo("150");
        assertThat(rows).hasSize(1);
    }

    @Test
    @DisplayName("staff pin the build they stand in without paying and without owning it")
    void staffPinForFree() {
        standIn(somebodyElses());

        showcase.pin(buyer);

        assertThat(purse.takes).isZero();
        assertThat(rows).singleElement().satisfies(one -> assertThat(one.row()).isEqualTo(Showcase.PINNED));
    }

    private static PlotId theirs() {
        return PlotId.of("creative", 0, 0);
    }

    private static PlotId somebodyElses() {
        return PlotId.of("creative", 1, 0);
    }

    private static PlotId unclaimed() {
        return PlotId.of("creative", 2, 0);
    }

    /** Put the buyer inside a plot, well away from its walls. */
    private void standIn(PlotId plot) {
        Mockito.when(buyer.getLocation()).thenReturn(new Location(creative, plot.x() * 36 + 10.5d, 64.0d, 10.5d));
    }

    private static PlotWorlds worlds() {
        return new PlotWorlds() {
            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return SPEC.world().equals(world) ? Optional.of(SPEC) : Optional.empty();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return List.of(SPEC);
            }
        };
    }

    /** One player's coins, counting every charge. */
    private static final class Purse implements Currency {

        BigDecimal balance = BigDecimal.ZERO;
        int takes;

        @Override
        public CurrencyId id() {
            return COINS;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public boolean paysOffline() {
            return true;
        }

        @Override
        public boolean isWhole() {
            return false;
        }

        @Override
        public Money balanceOf(UUID player) {
            return new Money(COINS, balance);
        }

        @Override
        public boolean take(UUID player, Money amount) {
            if (balance.compareTo(amount.amount()) < 0) {
                return false;
            }
            takes++;
            balance = balance.subtract(amount.amount());
            return true;
        }

        @Override
        public boolean give(UUID player, Money amount) {
            balance = balance.add(amount.amount());
            return true;
        }
    }
}
