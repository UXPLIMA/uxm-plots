package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.uxplima.plots.domain.archive.HallSort;
import com.uxplima.plots.domain.gallery.GallerySort;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every order the gallery and the hall can be read in has a word in the reader's language, and the sort button
 * says the word rather than the id.
 *
 * <p>A Turkish player read "Okunuş: newest" on the hall's sort button, and the gallery's said "trending".
 */
final class SortWordsTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private static final Path MESSAGES = Path.of("src", "main", "resources", "messages");

    private PlayerMock reader;
    private Messages turkish;

    @BeforeEach
    void setUp() throws IOException {
        reader = MockBukkit.mock().addPlayer();
        turkish = new Messages(
                MessageCatalogLoader.fromNodes(
                        Map.of(
                                TURKISH,
                                HoconConfigurationLoader.builder()
                                        .path(MESSAGES.resolve("messages_tr.conf"))
                                        .build()
                                        .load()),
                        TURKISH),
                LocaleSource.ofDefault(TURKISH));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("each order of the gallery reads in Turkish, and no two read alike")
    void everyGalleryOrderHasAWord() {
        List<String> words = new ArrayList<>();
        for (GallerySort sort : GallerySort.values()) {
            words.add(SortWords.of(sort, turkish, reader));
        }

        assertThat(words).doesNotHaveDuplicates().doesNotContain("trending", "rating", "visits", "newest", "oldest");
        assertThat(SortWords.of(GallerySort.NEWEST, turkish, reader)).isEqualTo("en yeni");
    }

    @Test
    @DisplayName("each order of the hall reads in Turkish, and no two read alike")
    void everyHallOrderHasAWord() {
        List<String> words = new ArrayList<>();
        for (HallSort sort : HallSort.values()) {
            words.add(SortWords.of(sort, turkish, reader));
        }

        assertThat(words).doesNotHaveDuplicates().doesNotContain("newest", "oldest", "place", "score");
    }

    @Test
    @DisplayName("no language file shows a player the order as its id")
    void noLineShowsTheId() throws IOException {
        List<String> raw = new ArrayList<>();
        try (var files = Files.list(MESSAGES)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".conf")).toList()) {
                String text = Files.readString(file, StandardCharsets.UTF_8);
                for (String id : List.of("<hall_sort>", "<gallery_sort>")) {
                    if (text.contains(id)) {
                        raw.add(file.getFileName() + " " + id);
                    }
                }
            }
        }

        // The key's own default is the line a language file that leaves the key out draws, so it is read too.
        String defaults = Files.readString(
                Path.of("src", "main", "java", "com", "uxplima", "plots", "application", "message", "Keys.java"),
                StandardCharsets.UTF_8);
        for (String id : List.of("<hall_sort>", "<gallery_sort>")) {
            if (defaults.contains(id)) {
                raw.add("Keys.java " + id);
            }
        }

        // The id stays a placeholder for a condition to compare. A line a player reads takes the word.
        assertThat(raw).isEmpty();
    }
}
