package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What a level unlocks, as the operator's file says it.
 *
 * <p>The adding up is the rule worth holding. An unlock at level three and another at level six are both
 * the player's when they reach six: a ladder that replaced rather than added would make every rung below
 * the one they are on worth nothing, and a player who reached six would silently lose what three gave them.
 *
 * <p>Both tables are here because the merges half was read by nothing at all until the slice that wrote
 * this file. The plots half was wired, the merges half was not, and the two are one line apart in the
 * reader.
 */
final class LevelFileTest {

    private final List<String> problems = new ArrayList<>();

    private LevelFile loaded(Path folder, String unlocks) throws IOException {
        Path file = folder.resolve("levels.conf");
        Files.writeString(file, "unlocks {\n" + unlocks + "\n}\n", StandardCharsets.UTF_8);
        return new LevelFile(file, problems::add);
    }

    @Test
    @DisplayName("an unlock counts for every level at or above it")
    void anunlockCountsUpward() throws IOException {
        LevelFile levels = loaded(folder(), "  \"3\" { extra-plots = 1 }\n  \"6\" { extra-plots = 2 }");

        assertThat(levels.extraPlotsAt(2)).isZero();
        assertThat(levels.extraPlotsAt(3)).isEqualTo(1);
        assertThat(levels.extraPlotsAt(5)).isEqualTo(1);
        assertThat(levels.extraPlotsAt(6))
                .describedAs("added and not replaced. A ladder that replaced would make every rung below"
                        + " the one they are on worth nothing, and reaching six would silently take away"
                        + " what three gave them")
                .isEqualTo(3);
    }

    @Test
    @DisplayName("the merges table is read the same way, and it is the one nothing read")
    void themergesTableAddsUpToo() throws IOException {
        LevelFile levels = loaded(folder(), "  \"6\" { extra-merges = 2 }\n  \"10\" { extra-merges = 5 }");

        assertThat(levels.extraMergesAt(5)).isZero();
        assertThat(levels.extraMergesAt(6)).isEqualTo(2);
        assertThat(levels.extraMergesAt(10))
                .describedAs("requirement seventy five says a level unlocks more plots and more merges."
                        + " This half was computed correctly and handed to nobody")
                .isEqualTo(7);
    }

    @Test
    @DisplayName("the two tables are counted apart, so one does not pay for the other")
    void thetwoTablesAreApart() throws IOException {
        LevelFile levels = loaded(folder(), "  \"4\" { extra-plots = 3 }");

        assertThat(levels.extraPlotsAt(4)).isEqualTo(3);
        assertThat(levels.extraMergesAt(4))
                .describedAs("an operator who wrote one number did not write the other")
                .isZero();
    }

    @Test
    @DisplayName("a catalogue entry a level grants is granted at that level and above")
    void acatalogueEntryIsGranted() throws IOException {
        LevelFile levels = loaded(
                folder(), "  \"4\" { catalogue = [\"floor/gold-veined\"] }\n  \"8\" { catalogue = [\"wall/banded\"] }");

        assertThat(levels.catalogueAt(3)).isEmpty();
        assertThat(levels.catalogueAt(4)).containsExactly("floor/gold-veined");
        assertThat(levels.catalogueAt(8))
                .describedAs("added, like every other rung, so reaching eight does not take four away")
                .containsExactlyInAnyOrder("floor/gold-veined", "wall/banded");
    }

    @Test
    @DisplayName("a name is lowered on the way in, because an operator types what reads well")
    void anameIsLowered() throws IOException {
        LevelFile levels =
                loaded(folder(), "  \"2\" { catalogue = [\"Floor/Gold-Veined\"], flags = [\"Explosions\"] }");

        assertThat(levels.catalogueAt(2))
                .describedAs("the shop and the unlock store speak in lower case, and an operator writing"
                        + " a capital should get what they meant rather than nothing")
                .containsExactly("floor/gold-veined");
        assertThat(levels.flagsAt(2)).containsExactly("explosions");
    }

    @Test
    @DisplayName("a rung with nothing on a list grants nothing from it")
    void anemptyListGrantsNothing() throws IOException {
        LevelFile levels = loaded(folder(), "  \"5\" { extra-plots = 2 }");

        assertThat(levels.catalogueAt(9)).isEmpty();
        assertThat(levels.flagsAt(9)).isEmpty();
    }

    @Test
    @DisplayName("no file at all is the shipped ladder and a line for the operator")
    void nofileIsTheShippedLadder() {
        LevelFile levels = new LevelFile(folder().resolve("nothing.conf"), problems::add);

        assertThat(levels.extraPlotsAt(10)).isZero();
        assertThat(problems).isNotEmpty();
    }

    @TempDir
    private Path temporary;

    private Path folder() {
        return temporary;
    }
}
