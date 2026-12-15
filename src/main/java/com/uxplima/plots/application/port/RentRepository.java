package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForRent;
import com.uxplima.plots.domain.sale.Tenancy;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface RentRepository {

    List<ForRent> allOffers();

    Optional<ForRent> offerOn(PlotId plot);

    void saveOffer(ForRent offer);

    void removeOffer(PlotId plot);

    Optional<Tenancy> tenancyOn(PlotId plot);

    List<Tenancy> tenanciesOf(UUID tenant);

    void saveTenancy(Tenancy tenancy);
}
