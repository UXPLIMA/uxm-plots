package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.uxplima.plots.application.port.Shelves;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.shop.Offer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every shelf read as one, with one shelf answering for each kind, for the list and the purchase alike.
 *
 * <p>The list took every shelf's offers for a kind, and the purchase took the first shelf's. A kind two shelves
 * both held, which is an operator writing a personality list's name into the shop file, showed the same thing
 * twice at two prices, and a click on the cheaper row charged the dearer one. The first shelf to claim a kind now
 * answers both questions, which is what this class always said it did.
 */
final class AllShelvesTest {

    private static final CurrencyId COINS = new CurrencyId("coins");

    private final Shelves discs = shelf(List.of(offer("music", "calm", 100), offer("music", "storm", 150)));
    private final Shelves shop = shelf(List.of(offer("music", "calm", 10), offer("floor", "marble", 40)));
    private final AllShelves all = new AllShelves(List.of(discs, shop));

    @Test
    @DisplayName("every kind once, in the order the shelves were handed over")
    void theKinds() {
        assertThat(all.kinds()).containsExactly("music", "floor");
    }

    @Test
    @DisplayName("a kind two shelves hold is listed from the first alone, and bought at the price it was listed at")
    void theFirstShelfAnswers() {
        assertThat(all.of("music")).containsExactly(offer("music", "calm", 100), offer("music", "storm", 150));
        assertThat(all.find("music", "calm")).contains(offer("music", "calm", 100));
    }

    @Test
    @DisplayName("a kind only the second shelf holds is listed and bought from it")
    void theSecondShelfAnswersItsOwn() {
        assertThat(all.of("floor")).containsExactly(offer("floor", "marble", 40));
        assertThat(all.find("FLOOR", "marble")).contains(offer("floor", "marble", 40));
    }

    @Test
    @DisplayName("nothing is sold that is not listed, and a kind nobody holds sells nothing")
    void nothingUnlisted() {
        assertThat(all.find("music", "marble")).isEmpty();
        assertThat(all.of("ambience")).isEmpty();
        assertThat(all.find("ambience", "calm")).isEmpty();
    }

    private static Offer offer(String kind, String id, long price) {
        return new Offer(kind, id, id, "stone", "", new Money(COINS, BigDecimal.valueOf(price)));
    }

    private static Shelves shelf(List<Offer> offers) {
        return new Shelves() {
            @Override
            public List<String> kinds() {
                return offers.stream().map(Offer::kind).distinct().toList();
            }

            @Override
            public List<Offer> of(String kind) {
                return offers.stream().filter(one -> one.kind().equals(kind)).toList();
            }

            @Override
            public Optional<Offer> find(String kind, String id) {
                return offers.stream()
                        .filter(one ->
                                one.kind().equalsIgnoreCase(kind) && one.id().equals(id))
                        .findFirst();
            }
        };
    }
}
