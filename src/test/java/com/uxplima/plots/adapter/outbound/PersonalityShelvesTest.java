package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.shop.Offer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The personality lists as rows a shop can draw, read through to the catalogue every time.
 *
 * <p>A view and never a copy: an operator who adds a disc and reloads sees it on sale without a restart, and one
 * who takes a price off sees it gone. The row carries the word, the icon, the node and the price, and leaves the
 * sound itself behind, because what a disc plays is nothing a shop has any business knowing.
 */
final class PersonalityShelvesTest {

    private final List<String> problems = new ArrayList<>();

    @Test
    @DisplayName("every personality kind is a shelf, and an entry is a row with its word, icon, node and price")
    void theRows(@TempDir Path folder) throws IOException {
        PersonalityShelves shelves = new PersonalityShelves(catalogue(folder, """
                otherside {
                  value = "minecraft:music_disc.otherside"
                  word = "Otherside"
                  icon = "MUSIC_DISC_OTHERSIDE"
                  permission = "uxmplots.music.otherside"
                  price { currency = "diamonds", amount = 16 }
                }
                """));

        assertThat(shelves.kinds()).containsExactly("music", "ambience", "time", "weather", "hologram");
        assertThat(shelves.of("music"))
                .containsExactly(new Offer(
                        "music",
                        "otherside",
                        "Otherside",
                        "MUSIC_DISC_OTHERSIDE",
                        "uxmplots.music.otherside",
                        new Money(new CurrencyId("diamonds"), BigDecimal.valueOf(16))));
        assertThat(shelves.find("MUSIC", "otherside")).isPresent();
    }

    @Test
    @DisplayName("a kind that is not a personality list and an id nobody wrote are nothing, rather than an error")
    void whatIsNotThere(@TempDir Path folder) throws IOException {
        PersonalityShelves shelves = new PersonalityShelves(catalogue(folder, ""));

        assertThat(shelves.of("floor")).isEmpty();
        assertThat(shelves.find("floor", "marble")).isEmpty();
        assertThat(shelves.find("music", "otherside")).isEmpty();
    }

    @Test
    @DisplayName("a disc added and reloaded is on the shelf at once, because the shelf reads the catalogue")
    void aReloadIsSeen(@TempDir Path folder) throws IOException {
        PersonalityCatalogue catalogue = catalogue(folder, "");
        PersonalityShelves shelves = new PersonalityShelves(catalogue);
        assertThat(shelves.of("music")).isEmpty();

        write(folder, "cat { value = \"minecraft:music_disc.cat\", word = \"Cat\", icon = \"MUSIC_DISC_CAT\" }");
        catalogue.load();

        assertThat(shelves.of("music")).extracting(Offer::id).containsExactly("cat");
    }

    private PersonalityCatalogue catalogue(Path folder, String music) throws IOException {
        write(folder, music);
        PersonalityCatalogue catalogue = new PersonalityCatalogue(folder, problems::add);
        catalogue.load();
        return catalogue;
    }

    private static void write(Path folder, String music) throws IOException {
        Path file = folder.resolve("catalogues").resolve("personality.conf");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "music {\n" + music + "\n}\n", StandardCharsets.UTF_8);
    }
}
