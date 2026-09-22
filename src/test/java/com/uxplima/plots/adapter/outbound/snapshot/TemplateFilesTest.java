package com.uxplima.plots.adapter.outbound.snapshot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The layouts an operator keeps.
 *
 * <p>Two things are worth testing here and one of them is the name. A template name becomes a file name,
 * and a plugin that wrote where it was told would write anywhere on the disk the operator's typing reached.
 * The other is the round trip, because a layout that reads back crooked is a layout that puts a house down
 * with its walls in the wrong place and nothing says so.
 */
final class TemplateFilesTest {

    private static final PlotId FROM = PlotId.of("creative", 2, 3);
    private static final Instant NOW = Instant.parse("2026-09-22T12:00:00Z");
    private static final PlotBounds BOUNDS = new PlotBounds(0, 0, 3, 3);

    @Test
    @DisplayName("what was kept reads back as the same layout")
    void theroundTripHolds(@TempDir Path folder) throws IOException {
        TemplateFiles files = new TemplateFiles(folder);
        BlockSnapshot layout = mixed("STONE");

        files.save("cottage", FROM, layout, NOW);

        assertThat(files.read("cottage")).contains(layout);
    }

    @Test
    @DisplayName("saving over one replaces it, because that is one intention rather than two")
    void savingOver(@TempDir Path folder) throws IOException {
        TemplateFiles files = new TemplateFiles(folder);
        files.save("cottage", FROM, mixed("STONE"), NOW);

        BlockSnapshot second = mixed("DIRT");
        files.save("cottage", FROM, second, NOW);

        assertThat(files.read("cottage")).contains(second);
        assertThat(files.all()).containsExactly("cottage");
    }

    @Test
    @DisplayName("a layout nobody kept reads back as nothing")
    void nothingKept(@TempDir Path folder) throws IOException {
        assertThat(new TemplateFiles(folder).read("cottage")).isEmpty();
        assertThat(new TemplateFiles(folder).all()).isEmpty();
    }

    @Nested
    @DisplayName("a name")
    final class Names {

        @Test
        @DisplayName("is letters, numbers, hyphens and underscores")
        void allowed() {
            assertThat(TemplateFiles.isAName("cottage")).isTrue();
            assertThat(TemplateFiles.isAName("stone-house_2")).isTrue();
        }

        @Test
        @DisplayName("is never a path")
        void neverAPath() {
            // A plugin that wrote where it was told would write anywhere on the disk the operator's typing
            // reached, and the operator would not have meant anything by it.
            assertThat(TemplateFiles.isAName("../../config")).isFalse();
            assertThat(TemplateFiles.isAName("houses/cottage")).isFalse();
            assertThat(TemplateFiles.isAName("cottage\\\\two")).isFalse();
            assertThat(TemplateFiles.isAName(".ssh")).isFalse();
        }

        @Test
        @DisplayName("is never empty and never endless")
        void bounded() {
            assertThat(TemplateFiles.isAName("")).isFalse();
            assertThat(TemplateFiles.isAName(" ")).isFalse();
            assertThat(TemplateFiles.isAName("a".repeat(64))).isFalse();
        }

        @Test
        @DisplayName("that is not one is refused rather than written somewhere else")
        void refused(@TempDir Path folder) {
            TemplateFiles files = new TemplateFiles(folder);

            assertThatThrownBy(() -> files.save("../escape", FROM, mixed("STONE"), NOW))
                    .isInstanceOf(IOException.class);
        }

        @Test
        @DisplayName("reads back whatever case it was typed in")
        void caseInsensitive(@TempDir Path folder) throws IOException {
            TemplateFiles files = new TemplateFiles(folder);
            files.save("cottage", FROM, mixed("STONE"), NOW);

            assertThat(files.read("COTTAGE")).isPresent();
        }
    }

    @Test
    @DisplayName("the folder is only made when something is kept in it")
    void nofolderUntilNeeded(@TempDir Path root) throws IOException {
        Path folder = root.resolve("templates");
        TemplateFiles files = new TemplateFiles(folder);

        assertThat(files.all()).isEmpty();
        assertThat(Files.exists(folder)).isFalse();

        files.save("cottage", FROM, mixed("STONE"), NOW);

        assertThat(Files.isDirectory(folder)).isTrue();
    }

    private static BlockSnapshot mixed(String second) {
        SnapshotBuilder builder = new SnapshotBuilder(BOUNDS, 0, 3);
        long blocks = builder.expected();
        for (long block = 0; block < blocks; block++) {
            builder.accept(block % 2 == 0 ? "AIR" : second);
        }
        return builder.build();
    }
}
