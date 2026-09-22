package com.uxplima.plots.adapter.outbound.contest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The editor's pen: one line changes and the rest of the file is still there afterwards.
 *
 * <p>This is the whole of what makes an in game editor safe on a file an operator also writes by hand. A
 * contest file holds more than the settings the editor has buttons for, and the parts it does not
 * know are the expensive ones: the reward ladder is what a contest pays out, and an editor that dropped it
 * would be discovered on the day nobody got paid.
 */
final class ContestSheetTest {

    @TempDir
    Path folder;

    private final List<String> said = new ArrayList<>();

    private ContestSheet sheet;

    /** A contest with a comment, a reward ladder and a key this release has no button for. */
    private static final String WRITTEN = """
            # The autumn build off. Ask before you change the hours: the weekend is what it is built around.
            name = "Autumn build off"
            theme = "A harbour"
            capacity = 24

            schedule {
              building-hours = 72
              locked-hours = 12
              judging-hours = 48
              repeat = "once"
            }

            rewards {
              1 = ["money 5000", "broadcast <player> won"]
              2 = ["money 2500"]
            }

            something-a-later-release-adds = true
            """;

    @BeforeEach
    void setUp() throws IOException {
        Files.writeString(folder.resolve("autumn.conf"), WRITTEN, StandardCharsets.UTF_8);
        sheet = new ContestSheet(folder, said::add);
    }

    @Test
    @DisplayName("the line it writes is the line that changes")
    void itWritesTheLine() throws IOException {
        assertThat(sheet.write("autumn", List.of("name"), "Winter build off")).isTrue();

        assertThat(read()).contains("Winter build off").doesNotContain("Autumn build off");
        assertThat(said).isEmpty();
    }

    @Test
    @DisplayName("a nested line is written where it belongs and nowhere else")
    void itWritesANestedLine() throws IOException {
        assertThat(sheet.write("autumn", List.of("schedule", "building-hours"), 96L))
                .isTrue();

        assertThat(read()).contains("96").contains("judging-hours");
    }

    @Test
    @DisplayName("lines only readable together are written in one save, so no file between them is refused")
    void severalLinesAreOneSave() throws IOException {
        assertThat(sheet.write(
                        "autumn",
                        Map.of(
                                List.of("judging", "public-share"), 0.6d,
                                List.of("judging", "jury-share"), 0.4d)))
                .isTrue();

        String after = read();
        assertThat(after).contains("public-share=0.6").contains("jury-share=0.4");
        assertThat(after)
                .describedAs("a write of two lines is still a write of the tree that was read")
                .contains("money 5000")
                .contains("something-a-later-release-adds");
        assertThat(said).isEmpty();
    }

    @Test
    @DisplayName("a batch naming no line is a caller's mistake, not a file written with nothing changed")
    void anEmptyBatchIsRefused() {
        assertThatThrownBy(() -> sheet.write("autumn", Map.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("the reward ladder survives a write, and it is the reason this class exists")
    void theLadderSurvives() throws IOException {
        sheet.write("autumn", List.of("capacity"), 40L);

        String after = read();
        assertThat(after)
                .describedAs("the editor has no button for the ladder, so an editor that rebuilt the file"
                        + " would take it away and nobody would find out until the contest paid nobody")
                .contains("money 5000")
                .contains("money 2500")
                .contains("broadcast");
    }

    @Test
    @DisplayName("a key this release has never heard of survives a write")
    void anUnknownKeySurvives() throws IOException {
        sheet.write("autumn", List.of("theme"), "A lighthouse");

        assertThat(read())
                .describedAs("this is what lets a server run a newer file on an older jar for the afternoon"
                        + " it takes to roll a release back")
                .contains("something-a-later-release-adds");
    }

    @Test
    @DisplayName("the comment above a key survives a write")
    void theCommentSurvives() throws IOException {
        sheet.write("autumn", List.of("capacity"), 40L);

        assertThat(read())
                .describedAs("an operator's note about why the hours are what they are is the first thing"
                        + " a rebuilt file loses, and the one they would not think to check")
                .contains("the weekend is what it is built around");
    }

    @Test
    @DisplayName("there is no contest to write, so nothing is written and the console is told")
    void itRefusesAContestThatIsNotThere() {
        assertThat(sheet.write("spring", List.of("name"), "Spring")).isFalse();
        assertThat(said)
                .hasSize(1)
                .first(org.assertj.core.api.InstanceOfAssertFactories.STRING)
                .contains("spring.conf");
    }

    @Test
    @DisplayName("an id that could name a file outside the folder writes nothing")
    void itRefusesAnIdThatClimbsOut() {
        assertThat(sheet.write("../config", List.of("name"), "no")).isFalse();
        assertThat(sheet.delete("../config")).isFalse();
        assertThat(sheet.has("../config")).isFalse();
        assertThat(said).isNotEmpty();
    }

    @Test
    @DisplayName("deleting the contest deletes its file and nothing else")
    void itDeletes() {
        assertThat(sheet.has("autumn")).isTrue();

        assertThat(sheet.delete("autumn")).isTrue();

        assertThat(sheet.has("autumn")).isFalse();
        assertThat(sheet.delete("autumn"))
                .describedAs("a second delete is not a failure, it is a contest that is already gone")
                .isFalse();
        assertThat(said).isEmpty();
    }

    private String read() throws IOException {
        return Files.readString(folder.resolve("autumn.conf"), StandardCharsets.UTF_8);
    }
}
