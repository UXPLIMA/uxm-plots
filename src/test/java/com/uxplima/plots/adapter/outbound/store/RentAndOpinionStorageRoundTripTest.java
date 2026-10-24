package com.uxplima.plots.adapter.outbound.store;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.uxplima.plots.bootstrap.SchemaMigrations;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.GuestbookNote;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Rating;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.sale.ForRent;
import com.uxplima.plots.domain.sale.Tenancy;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import com.uxplima.uxmlib.storage.testing.EveryBackend;
import com.uxplima.uxmlib.storage.testing.RealDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.slf4j.helpers.NOPLogger;

/**
 * A rent, a rating and a guestbook note come back from the disk exactly as they went in.
 *
 * <p>Each is something a player paid for or wrote. A price that came back rounded, a tenancy that lost a day, a
 * rating whose categories came back in another order, or a note that lost its pin or its letters would be read by
 * the player after a restart as the server taking something from them. Each store is written through one instance
 * and read through a second that shares nothing with it but the file.
 */
@SuppressWarnings("NullAway.Init") // every field is set by open(), which every test calls first
final class RentAndOpinionStorageRoundTripTest {

    private static final PlotId PLOT = PlotId.of("creative", 4, -2);
    private static final Instant WHEN = Instant.ofEpochMilli(1_758_000_000_000L);

    private Database database;
    private StorageSettings storage;

    private void open(RealDatabase real) {
        storage = real.settings();
        database = real.open();
        SchemaMigrations.apply(storage, database, getClass().getClassLoader());
    }

    @AfterEach
    void tearDown() {
        database.close();
    }

    @EveryBackend
    @DisplayName("an offer to rent and the tenancy it made come back with the price, the period and both dates")
    void aRentSurvivesARestart(RealDatabase real) {
        open(real);
        UUID owner = UUID.randomUUID();
        ForRent offer = new ForRent(
                PLOT, owner, new Money(new CurrencyId("coins"), new BigDecimal("12.50")), Duration.ofDays(7), WHEN);
        Tenancy tenancy = new Tenancy(PLOT, UUID.randomUUID(), owner, WHEN, WHEN.plus(Duration.ofDays(7)));
        SqlRentRepository writing = new SqlRentRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.saveOffer(offer);
        writing.saveTenancy(tenancy);
        SqlRentRepository reading = new SqlRentRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.offerOn(PLOT)).contains(offer);
        assertThat(reading.tenancyOn(PLOT)).contains(tenancy);
    }

    @EveryBackend
    @DisplayName("a rating scored part by part comes back with every part, in the order the operator wrote them")
    void aRatingSurvivesARestart(RealDatabase real) {
        open(real);
        Map<String, Stars> parts = new LinkedHashMap<>();
        parts.put("theme", new Stars(5));
        parts.put("detail", new Stars(3));
        parts.put("effort", new Stars(4));
        Rating rating = Rating.scored(PLOT, UUID.randomUUID(), parts, WHEN);
        SqlRatingRepository writing = new SqlRatingRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(rating);
        SqlRatingRepository reading = new SqlRatingRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.find(PLOT, rating.voter())).contains(rating);
        assertThat(reading.find(PLOT, rating.voter()).orElseThrow().byCategory().keySet())
                .describedAs("every window draws the parts in this order")
                .containsExactly("theme", "detail", "effort");
    }

    @EveryBackend
    @DisplayName("a pinned note and a plain one come back with their letters, their pin and their order")
    void theGuestbookSurvivesARestart(RealDatabase real) {
        open(real);
        GuestbookNote plain =
                new GuestbookNote(PLOT, UUID.randomUUID(), text("Çok güzel bir fener"), WHEN.plusSeconds(60), false);
        GuestbookNote pinned = new GuestbookNote(PLOT, UUID.randomUUID(), text("First to visit!"), WHEN, true);
        SqlGuestbookRepository writing = new SqlGuestbookRepository(database, storage, NOPLogger.NOP_LOGGER);
        writing.load();

        writing.save(plain);
        writing.save(pinned);
        SqlGuestbookRepository reading = new SqlGuestbookRepository(database, storage, NOPLogger.NOP_LOGGER);
        reading.load();

        assertThat(reading.of(PLOT))
                .describedAs("the pinned note on top although it is the older one")
                .containsExactly(pinned, plain);
    }

    private static NoteText text(String raw) {
        return NoteText.of(raw, 120, List.of());
    }
}
