package com.uxplima.plots.application.port;

import java.util.Optional;

import com.uxplima.plots.domain.CurrencyId;
import org.jspecify.annotations.NullMarked;

/**
 * The ways to pay that this server offers, as the operator wrote them.
 *
 * <p>A currency that is declared and whose plugin is missing is still in the list. It answers that it is
 * not ready, and whatever wanted to use it says so and stops. Taking it out of the list instead would make
 * the ids already in the database mean nothing, and installing the plugin later would not bring them back.
 */
@NullMarked
public interface Currencies {

    /** One currency by its id, or nothing when the file declares none by that name. */
    Optional<Currency> find(CurrencyId id);

    /**
     * The one a price with no currency written on it is in.
     *
     * <p>The first the operator ordered. A file that names no currency anywhere still has to price
     * something, and asking every price to repeat the same word is how a file grows a mistake.
     */
    Optional<Currency> preferred();
}
