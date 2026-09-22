package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.uxplima.plots.domain.gallery.GallerySort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every order the gallery can sort by is one the shipped gallery offers.
 *
 * <p>Requirement forty says the gallery sorts by rating, by visits, by trending, by newest and by tips
 * received. The orders a window offers are the {@code sorts} list of its file, and the sort button walks
 * that list and nothing else. The tips order arrived with the boards, after the gallery file was written,
 * and the file never learned it: the code could sort by tips and no player could ask it to.
 *
 * <p>Asked of the enum rather than of a copy of its names, so an order added later is an order the shipped
 * window has to offer. An operator may still take one out of their own copy; that is theirs to decide, and
 * the file says what it costs.
 */
final class EveryGalleryOrderIsOfferedTest {

    private static final Path GALLERY = Path.of("src", "main", "resources", "menus", "gallery.conf");

    @Test
    @DisplayName("every order the gallery knows is in the shipped gallery's sorts list")
    void everyOrderIsOffered() throws IOException {
        List<String> offered =
                sortsIn(HoconConfigurationLoader.builder().path(GALLERY).build().load());

        assertThat(offered)
                .describedAs(
                        "no sorts list was found, which is a file that moved rather than a gallery with" + " one order")
                .isNotEmpty();
        assertThat(offered)
                .describedAs("an order the code has and the file does not offer is one no player can reach:"
                        + " the sort button walks the file's list and nothing else")
                .containsAll(
                        Arrays.stream(GallerySort.values()).map(GallerySort::id).toList());
    }

    @Test
    @DisplayName("every order the shipped gallery offers is one the gallery knows")
    void everyOfferIsAnOrder() throws IOException {
        List<String> unknown = new ArrayList<>();
        for (String offered :
                sortsIn(HoconConfigurationLoader.builder().path(GALLERY).build().load())) {
            if (GallerySort.parse(offered).isEmpty()) {
                unknown.add(offered);
            }
        }

        assertThat(unknown)
                .describedAs("an order the code does not know leaves the gallery where it was, so the button"
                        + " seems to do nothing on that click")
                .isEmpty();
    }

    /** Every entry of every {@code sorts} list in the tree. */
    private static List<String> sortsIn(ConfigurationNode node) {
        List<String> found = new ArrayList<>();
        if (node.isMap()) {
            node.childrenMap().forEach((name, child) -> {
                if ("sorts".equals(String.valueOf(name)) && child.isList()) {
                    child.childrenList().forEach(entry -> found.add(entry.getString("")));
                } else {
                    found.addAll(sortsIn(child));
                }
            });
        } else if (node.isList()) {
            node.childrenList().forEach(entry -> found.addAll(sortsIn(entry)));
        }
        return found;
    }
}
