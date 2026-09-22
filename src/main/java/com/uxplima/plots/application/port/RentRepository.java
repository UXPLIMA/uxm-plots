package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForRent;
import com.uxplima.plots.domain.sale.Tenancy;
import org.jspecify.annotations.NullMarked;

/**
 * Which plots are up to rent, and who is renting what.
 *
 * <p>Two things that belong together and are not the same. A sign can be up while nobody is renting, and a
 * tenancy runs on whether or not the sign is still up.
 *
 * <p>A tenancy is never deleted for having run out. Whether it runs is worked out from the clock, and the
 * row is worth keeping: it is how a tenant who comes back next month is offered a renewal rather than a
 * fresh start, and how an owner can see who has been building here.
 */
@NullMarked
public interface RentRepository {

    /** Every plot on offer, newest sign first. */
    List<ForRent> allOffers();

    /** What one plot is offered at, when it is offered. */
    Optional<ForRent> offerOn(PlotId plot);

    /** Put a sign up, or change the terms on one that is already there. */
    void saveOffer(ForRent offer);

    /** Take a sign down, which is the only thing about renting that is ever deleted. */
    void removeOffer(PlotId plot);

    /** Who is renting one plot, whether or not their time has run out. */
    Optional<Tenancy> tenancyOn(PlotId plot);

    /** Every plot one player is renting, whether or not their time has run out. */
    List<Tenancy> tenanciesOf(UUID tenant);

    /** Write a tenancy, whether it is new or renewed. */
    void saveTenancy(Tenancy tenancy);
}
