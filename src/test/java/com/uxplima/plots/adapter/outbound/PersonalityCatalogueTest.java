package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.personality.Kind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What an owner may make their plot sound like, as the operator's file says it.
 *
 * <p>The length is the part worth holding. A disc runs for minutes and is played once; a sound loop is a
 * few seconds long and falls silent unless something sends it again. The two are the same list and the
 * only thing that tells them apart is a number the operator wrote, so an entry with no number has to mean
 * the disc and never the loop: got that backwards, every plot with a disc on it plays the first note over
 * and over and the tune never arrives.
 */
final class PersonalityCatalogueTest {

    private static final Instant NOON = Instant.parse("2026-09-22T12:00:00Z");

    private final List<String> problems = new ArrayList<>();

    private PersonalityCatalogue loaded(Path folder, String music) throws IOException {
        Path file = folder.resolve("catalogues").resolve("personality.conf");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "music {\n" + music + "\n}\n", StandardCharsets.UTF_8);
        PersonalityCatalogue catalogue = new PersonalityCatalogue(folder, problems::add);
        catalogue.load();
        return catalogue;
    }

    @Test
    @DisplayName("an entry with no length is played once, which is what a disc wants")
    void nolengthIsPlayedOnce(@TempDir Path folder) throws IOException {
        PersonalityCatalogue catalogue = loaded(folder, "  cat { value = \"minecraft:music_disc.cat\" }");

        PersonalityCatalogue.Entry disc = catalogue.find(Kind.MUSIC, "cat").orElseThrow();

        assertThat(disc.loops()).isFalse();
        assertThat(disc.dueAgain(NOON, NOON.plus(Duration.ofHours(1L))))
                .describedAs("a disc runs for minutes. Sent again every few seconds it is a plot where"
                        + " the first note plays over and over and the tune never arrives")
                .isFalse();
    }

    @Test
    @DisplayName("an entry with a length is sent again when the length has run out")
    void alengthIsALoop(@TempDir Path folder) throws IOException {
        PersonalityCatalogue catalogue =
                loaded(folder, "  cave { value = \"minecraft:ambient.cave\", loop-seconds = 13 }");

        PersonalityCatalogue.Entry loop = catalogue.find(Kind.MUSIC, "cave").orElseThrow();

        assertThat(loop.loops()).isTrue();
        assertThat(loop.loop()).isEqualTo(Duration.ofSeconds(13L));
        assertThat(loop.dueAgain(NOON, NOON.plusSeconds(12L)))
                .describedAs("sent again early it overlaps itself")
                .isFalse();
        assertThat(loop.dueAgain(NOON, NOON.plusSeconds(13L)))
                .describedAs("and the moment it has run out there is silence until it goes again")
                .isTrue();
        assertThat(loop.dueAgain(NOON, NOON.plusSeconds(600L))).isTrue();
    }

    @Test
    @DisplayName("a length below zero is read as no length rather than as a loop that never rests")
    void anegativeLengthIsNoLength(@TempDir Path folder) throws IOException {
        PersonalityCatalogue catalogue =
                loaded(folder, "  odd { value = \"minecraft:ambient.cave\", loop-seconds = -5 }");

        PersonalityCatalogue.Entry entry = catalogue.find(Kind.MUSIC, "odd").orElseThrow();

        assertThat(entry.loops())
                .describedAs("a negative length would be due again the instant it was sent, which is the"
                        + " same sound every tick for as long as somebody stands there")
                .isFalse();
    }

    @Test
    @DisplayName("an entry that says nothing about what it is, is not offered")
    void anentryWithNoValueIsDropped(@TempDir Path folder) throws IOException {
        PersonalityCatalogue catalogue = loaded(folder, "  empty { word = \"Nothing\" }");

        assertThat(catalogue.of(Kind.MUSIC)).isEmpty();
        assertThat(problems).isNotEmpty();
    }
}
