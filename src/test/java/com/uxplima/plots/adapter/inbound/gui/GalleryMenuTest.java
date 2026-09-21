package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.gallery.GalleryQuery;
import com.uxplima.plots.domain.gallery.GallerySort;
import com.uxplima.uxmlib.menu.eval.PageRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * What the window file asked for, read as a query.
 *
 * <p>Every word here came out of a file an operator edits on a live server, so the cases that matter are
 * the ones where they got it wrong. A sort nobody has heard of, a tag that is not a tag, a world that does
 * not exist: none of them may empty the gallery, because a typo in one button should cost that button and
 * not every row.
 */
final class GalleryMenuTest {

    private static final int PAGE_SIZE = 45;

    @Nested
    @DisplayName("what a button asked for")
    final class Asked {

        @Test
        @DisplayName("is everything when the file set no filter at all")
        void readsAnEmptyRequest() {
            GalleryQuery query = GalleryMenu.queryOf(request(GallerySort.DEFAULT.id(), Map.of()));

            assertThat(query).isEqualTo(GalleryQuery.EVERYTHING);
        }

        @Test
        @DisplayName("holds every filter the file wrote at once")
        void readsAllOfThem() {
            GalleryQuery query = GalleryMenu.queryOf(request(
                    "visits",
                    Map.of(
                            "world",
                            "creative",
                            "tag",
                            "medieval, interior",
                            "search",
                            "cathedral",
                            "unrated",
                            "true")));

            assertThat(query.sort()).isEqualTo(GallerySort.VISITS);
            assertThat(query.inWorld()).contains("creative");
            assertThat(query.tags()).containsExactlyInAnyOrder(new PlotTag("medieval"), new PlotTag("interior"));
            assertThat(query.search()).isEqualTo("cathedral");
            assertThat(query.unratedOnly()).isTrue();
        }

        @Test
        @DisplayName("clears a filter the file set to nothing, which is what a right click writes")
        void readsAClearedFilter() {
            GalleryQuery query = GalleryMenu.queryOf(
                    request("trending", Map.of("world", "", "tag", "", "search", "", "unrated", "")));

            assertThat(query.inWorld()).isEmpty();
            assertThat(query.tags()).isEmpty();
            assertThat(query.search()).isEmpty();
            assertThat(query.unratedOnly()).isFalse();
        }
    }

    @Nested
    @DisplayName("what a button got wrong")
    final class Wrong {

        @Test
        @DisplayName("falls back to the opening order when the file names one nobody has heard of")
        void survivesAnUnknownSort() {
            assertThat(GalleryMenu.queryOf(request("by-vibes", Map.of())).sort())
                    .isEqualTo(GallerySort.DEFAULT);
        }

        @Test
        @DisplayName("drops the word that is not a tag and keeps the ones that are")
        void survivesAWordThatIsNotATag() {
            GalleryQuery query = GalleryMenu.queryOf(request("trending", Map.of("tag", "medieval, Pixel Art, farm")));

            assertThat(query.tags()).containsExactlyInAnyOrder(new PlotTag("medieval"), new PlotTag("farm"));
        }

        @Test
        @DisplayName("reads anything but true as every plot, so a typo does not empty the gallery")
        void readsAnythingButTrueAsEveryPlot() {
            assertThat(GalleryMenu.queryOf(request("trending", Map.of("unrated", "yes")))
                            .unratedOnly())
                    .isFalse();
            assertThat(GalleryMenu.queryOf(request("trending", Map.of("unrated", "TRUE")))
                            .unratedOnly())
                    .isTrue();
        }

        @Test
        @DisplayName("keeps a world nobody has heard of, because the answer is an empty gallery and not a wrong one")
        void keepsAnUnknownWorld() {
            // The worlds are the operator's and a world may be added while the server runs. Dropping one
            // this plugin has not read would silently show every world instead of none, which is a filter
            // that lies rather than one that finds nothing.
            assertThat(GalleryMenu.queryOf(request("trending", Map.of("world", "nowhere")))
                            .inWorld())
                    .contains("nowhere");
        }
    }

    private static PageRequest request(String sort, Map<String, String> filters) {
        return new PageRequest(0, PAGE_SIZE, sort, filters);
    }
}
