package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.PlotTag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The words an operator offers, read off a file.
 *
 * <p>The cases below are the ways an operator gets it wrong at two in the morning on a live server: an id
 * that is not an id, one word written twice, a file that is not there at all. None of them may cost the
 * server its start, and every one of them has to reach the console with enough to fix it.
 */
final class TagCatalogueTest {

    @TempDir
    Path folder;

    private final List<String> said = new ArrayList<>();

    @Nested
    @DisplayName("a file an operator wrote")
    final class AFile {

        @Test
        @DisplayName("is read in the order it was written")
        void keepsTheWrittenOrder() throws IOException {
            TagCatalogue catalogue = catalogueOf("""
                    max-per-plot = 3
                    tags = [
                      { id = "redstone", word = "Redstone", icon = "REDSTONE_TORCH", permission = "" }
                      { id = "medieval", word = "Medieval", icon = "COBBLESTONE",    permission = "" }
                      { id = "farm",     word = "Farm",     icon = "WHEAT",          permission = "" }
                    ]
                    """);

            assertThat(catalogue.all().stream().map(TagCatalogue.Entry::tag).map(PlotTag::id))
                    .containsExactly("redstone", "medieval", "farm");
            assertThat(catalogue.maxPerPlot()).isEqualTo(3);
            assertThat(said).isEmpty();
        }

        @Test
        @DisplayName("names its own node, so nothing in the code knows what a rank is called")
        void carriesThePermissionTheOperatorWrote() throws IOException {
            TagCatalogue catalogue = catalogueOf("""
                    tags = [
                      { id = "spawn", word = "Spawn", icon = "BEACON", permission = "whatever.they.called.it" }
                      { id = "farm",  word = "Farm",  icon = "WHEAT",  permission = "" }
                    ]
                    """);

            assertThat(catalogue.find(new PlotTag("spawn")).orElseThrow().permission())
                    .isEqualTo("whatever.they.called.it");
            assertThat(catalogue.find(new PlotTag("spawn")).orElseThrow().freeToAll())
                    .isFalse();
            assertThat(catalogue.find(new PlotTag("farm")).orElseThrow().freeToAll())
                    .isTrue();
        }

        @Test
        @DisplayName("reads as the id when no word is written, rather than drawing an empty line")
        void fallsBackToTheId() throws IOException {
            TagCatalogue catalogue = catalogueOf("""
                    tags = [ { id = "farm" } ]
                    """);

            assertThat(catalogue.find(new PlotTag("farm")).orElseThrow().word()).isEqualTo("farm");
        }
    }

    @Nested
    @DisplayName("a file an operator got wrong")
    final class Wrong {

        @Test
        @DisplayName("loses the one entry whose id is not an id, and says which")
        void dropsOneBadEntry() throws IOException {
            TagCatalogue catalogue = catalogueOf("""
                    tags = [
                      { id = "Pixel Art", word = "Pixel art" }
                      { id = "farm",      word = "Farm" }
                    ]
                    """);

            assertThat(catalogue.count()).isEqualTo(1);
            assertThat(said).anySatisfy(line -> assertThat(line).contains("Pixel Art"));
        }

        @Test
        @DisplayName("keeps the first of a word written twice, and says so")
        void keepsTheFirstOfADuplicate() throws IOException {
            TagCatalogue catalogue = catalogueOf("""
                    tags = [
                      { id = "farm", word = "Farm",  icon = "WHEAT" }
                      { id = "farm", word = "Farms", icon = "CARROT" }
                    ]
                    """);

            assertThat(catalogue.count()).isEqualTo(1);
            assertThat(catalogue.find(new PlotTag("farm")).orElseThrow().word()).isEqualTo("Farm");
            assertThat(said).anySatisfy(line -> assertThat(line).contains("twice"));
        }

        @Test
        @DisplayName("costs the tags and not the server when the file is not there")
        void survivesAMissingFile() {
            TagCatalogue catalogue = new TagCatalogue(folder.resolve("tags.conf"), said::add);

            assertThat(catalogue.all()).isEmpty();
            assertThat(catalogue.maxPerPlot()).isEqualTo(TagCatalogue.DEFAULT_MAX_PER_PLOT);
            assertThat(said).isNotEmpty();
        }
    }

    @Nested
    @DisplayName("the shipped catalogue")
    final class Shipped {

        @Test
        @DisplayName("is read without a word of complaint, which is what a first install gets")
        void readsCleanly() {
            TagCatalogue catalogue =
                    new TagCatalogue(Path.of("src", "main", "resources", "catalogues", "tags.conf"), said::add);

            assertThat(said).isEmpty();
            assertThat(catalogue.count()).isGreaterThan(1);
            assertThat(catalogue.maxPerPlot()).isPositive();
        }
    }

    private TagCatalogue catalogueOf(String written) throws IOException {
        Path file = folder.resolve("tags.conf");
        Files.writeString(file, written, StandardCharsets.UTF_8);
        return new TagCatalogue(file, said::add);
    }
}
