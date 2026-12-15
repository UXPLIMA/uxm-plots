package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.RentRepository;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForRent;
import com.uxplima.plots.domain.sale.Tenancy;
import org.junit.jupiter.api.Test;

class RentPlotTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID TENANT = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final PlotId LET = PlotId.of("creative", 0, 0);
    private static final PlotId FREE = PlotId.of("creative", 1, 0);

    private final Map<PlotId, Plot> plots = new HashMap<>();
    private final Rents rents = new Rents();
    private final RentPlot renting = new RentPlot(plotsOf(plots), rents, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void aPlotSomebodyIsRentingIsNotOnOffer() {
        offer(LET);
        offer(FREE);
        rents.saveTenancy(
                new Tenancy(LET, TENANT, OWNER, NOW.minus(Duration.ofHours(1)), NOW.plus(Duration.ofDays(1))));

        assertThat(renting.onOffer()).extracting(ForRent::plot).containsExactly(FREE);
    }

    @Test
    void aPlotWhoseTenancyRanOutIsOnOfferAgain() {
        offer(LET);
        rents.saveTenancy(
                new Tenancy(LET, TENANT, OWNER, NOW.minus(Duration.ofDays(2)), NOW.minus(Duration.ofDays(1))));

        assertThat(renting.onOffer()).extracting(ForRent::plot).containsExactly(LET);
    }

    private void offer(PlotId id) {
        plots.put(id, Plot.claimedBy(id, OWNER, NOW.minus(Duration.ofDays(30))));
        rents.saveOffer(new ForRent(
                id,
                OWNER,
                Money.parse("10", new CurrencyId("coins")).orElseThrow(),
                Duration.ofDays(1),
                NOW.minus(Duration.ofDays(3))));
    }

    private static PlotRepository plotsOf(Map<PlotId, Plot> held) {
        return (PlotRepository) Proxy.newProxyInstance(
                PlotRepository.class.getClassLoader(), new Class<?>[] {PlotRepository.class}, (proxy, method, args) -> {
                    if (method.getName().equals("find")) {
                        return Optional.ofNullable(held.get((PlotId) args[0]));
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private static final class Rents implements RentRepository {

        private final Map<PlotId, ForRent> offers = new HashMap<>();
        private final Map<PlotId, Tenancy> tenancies = new HashMap<>();

        @Override
        public List<ForRent> allOffers() {
            return new ArrayList<>(offers.values());
        }

        @Override
        public Optional<ForRent> offerOn(PlotId plot) {
            return Optional.ofNullable(offers.get(plot));
        }

        @Override
        public void saveOffer(ForRent offer) {
            offers.put(offer.plot(), offer);
        }

        @Override
        public void removeOffer(PlotId plot) {
            offers.remove(plot);
        }

        @Override
        public Optional<Tenancy> tenancyOn(PlotId plot) {
            return Optional.ofNullable(tenancies.get(plot));
        }

        @Override
        public List<Tenancy> tenanciesOf(UUID tenant) {
            return tenancies.values().stream()
                    .filter(tenancy -> tenancy.tenant().equals(tenant))
                    .toList();
        }

        @Override
        public void saveTenancy(Tenancy tenancy) {
            tenancies.put(tenancy.plot(), tenancy);
        }
    }
}
