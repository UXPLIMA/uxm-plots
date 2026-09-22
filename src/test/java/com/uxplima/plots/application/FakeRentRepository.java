package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.RentRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForRent;
import com.uxplima.plots.domain.sale.Tenancy;

/** The lettings in two lists, one sign and one tenancy per plot the way the real one keeps them. */
final class FakeRentRepository implements RentRepository {

    private final List<ForRent> offers = new ArrayList<>();
    private final List<Tenancy> tenancies = new ArrayList<>();

    @Override
    public List<ForRent> allOffers() {
        return offers.stream()
                .sorted(Comparator.comparing(ForRent::listedAt).reversed())
                .toList();
    }

    @Override
    public Optional<ForRent> offerOn(PlotId plot) {
        return offers.stream().filter(offer -> offer.plot().equals(plot)).findFirst();
    }

    @Override
    public void saveOffer(ForRent offer) {
        removeOffer(offer.plot());
        offers.add(offer);
    }

    @Override
    public void removeOffer(PlotId plot) {
        offers.removeIf(offer -> offer.plot().equals(plot));
    }

    @Override
    public Optional<Tenancy> tenancyOn(PlotId plot) {
        return tenancies.stream().filter(one -> one.plot().equals(plot)).findFirst();
    }

    @Override
    public List<Tenancy> tenanciesOf(UUID tenant) {
        return tenancies.stream().filter(one -> one.tenant().equals(tenant)).toList();
    }

    @Override
    public void saveTenancy(Tenancy tenancy) {
        tenancies.removeIf(one -> one.plot().equals(tenancy.plot()));
        tenancies.add(tenancy);
    }

    /** How many tenancies are held, run out or not, which the tests read. */
    int tenancyCount() {
        return tenancies.size();
    }
}
