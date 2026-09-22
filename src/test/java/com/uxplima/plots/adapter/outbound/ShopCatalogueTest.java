package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.shop.Offer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The price list for everything the shop sells that is not a disc.
 *
 * <p>The kinds are the operator's words and this class knows none of them. That is the whole point of it:
 * the shop sold discs and ambiences because it was written against an enum of four, and adding a fifth
 * thing to sell meant a new constant, a new branch and a new window. Here it is a block in a file.
 */
final class ShopCatalogueTest {

    private final List<String> problems = new ArrayList<>();

    private ShopCatalogue loaded(Path folder, String body) throws IOException {
        Path file = folder.resolve("catalogues").resolve("shop.conf");
        Files.createDirectories(file.getParent());
        Files.writeString(file, body, StandardCharsets.UTF_8);
        return new ShopCatalogue(folder, problems::add);
    }

    @Test
    @DisplayName("a block is a kind and this class knows none of their names")
    void ablockIsAKind(@TempDir Path folder) throws IOException {
        ShopCatalogue catalogue = loaded(
                folder,
                "floor {\n  gold { word = \"Gold\", icon = \"GOLD_BLOCK\","
                        + " price { currency = \"coins\", amount = 500 } }\n}\n"
                        + "something-nobody-has-thought-of-yet {\n  thing { word = \"Thing\" }\n}\n");

        assertThat(catalogue.kinds())
                .describedAs("an eighth kind is a block in a file and not a constant, a branch and a"
                        + " window. By name, because HOCON hands its children back in a hash's order and"
                        + " this test is what found that out: the first version of it claimed file order"
                        + " and came back with the two blocks the wrong way round")
                .containsExactly("floor", "something-nobody-has-thought-of-yet");
        assertThat(catalogue.of("floor")).singleElement().satisfies(offer -> {
            assertThat(offer.id()).isEqualTo("gold");
            assertThat(offer.word()).isEqualTo("Gold");
            assertThat(offer.costs()).isPresent();
        });
    }

    @Test
    @DisplayName("an entry with no price is offered and not sold, which is the node's half of the gate")
    void nopriceIsStillAnOffer(@TempDir Path folder) throws IOException {
        ShopCatalogue catalogue =
                loaded(folder, "floor {\n  ranked { word = \"Ranked\", permission = \"some.node\" }\n}\n");

        Offer offer = catalogue.find("floor", "ranked").orElseThrow();

        assertThat(offer.costs())
                .describedAs(
                        "a node and a price are two ways of coming by a thing rather than two halves" + " of one gate")
                .isEmpty();
        assertThat(offer.freeToAll()).isFalse();
    }

    @Test
    @DisplayName("a price with no currency is not a price, and the operator is told")
    void ahalfWrittenPriceIsRefused(@TempDir Path folder) throws IOException {
        ShopCatalogue catalogue =
                loaded(folder, "floor {\n  broken { word = \"Broken\", price { amount = 500 } }\n}\n");

        assertThat(catalogue.find("floor", "broken").orElseThrow().costs())
                .describedAs("sold at a price nobody can pay, the row is drawn and the till refuses. Not"
                        + " for sale at all is the honest answer")
                .isEmpty();
        assertThat(problems).isNotEmpty();
    }

    @Test
    @DisplayName("a name is found however it was typed, because a player types what they read")
    void anameIsFoundEitherWay(@TempDir Path folder) throws IOException {
        ShopCatalogue catalogue = loaded(folder, "floor {\n  gold { word = \"Gold\" }\n}\n");

        assertThat(catalogue.find("FLOOR", " Gold ")).isPresent();
    }

    @Test
    @DisplayName("no file at all is a server that sells only what the discs offer")
    void nofileIsNoShelves(@TempDir Path folder) {
        ShopCatalogue catalogue = new ShopCatalogue(folder, problems::add);

        assertThat(catalogue.kinds())
                .describedAs("no file is not a defect. It is a server that wants none of this, which the"
                        + " brief says every one of these has to be able to be")
                .isEmpty();
        assertThat(problems).isEmpty();
    }
}
