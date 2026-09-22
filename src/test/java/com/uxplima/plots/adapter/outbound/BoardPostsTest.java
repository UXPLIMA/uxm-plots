package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.board.BoardKind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The boards an operator has planted.
 *
 * <p>The command writes this file and the operator edits it afterwards, so the two have to agree: a write
 * that dropped what they had changed would be a plugin that undoes their work every time they move a sign.
 */
final class BoardPostsTest {

    @TempDir
    Path folder;

    private final List<String> said = new ArrayList<>();

    private BoardPosts posts() {
        return new BoardPosts(folder.resolve(BoardPosts.FILE), said::add);
    }

    private static BoardPosts.Post post(String id, BoardKind board) {
        return new BoardPosts.Post(id, board, "world", 0.5d, 70.0d, 12.5d, 10, 0.28d, "", "#%place% %name%");
    }

    @Test
    @DisplayName("a file that is not there is no boards rather than a failure")
    void nofileIsNoBoards() {
        assertThat(posts().all()).isEmpty();
        assertThat(said).isEmpty();
    }

    @Test
    @DisplayName("what is planted is written down and read back")
    void plantingWritesItDown() {
        BoardPosts file = posts();

        assertThat(file.plant(post("spawn", BoardKind.RATING))).isTrue();

        assertThat(file.all()).singleElement().satisfies(one -> {
            assertThat(one.id()).isEqualTo("spawn");
            assertThat(one.board()).isEqualTo(BoardKind.RATING);
            assertThat(one.world()).isEqualTo("world");
            assertThat(one.z()).isEqualTo(12.5d);
        });
    }

    @Test
    @DisplayName("planting under a name that stands replaces it, which is what moving two blocks means")
    void plantingAgainReplacesIt() {
        BoardPosts file = posts();
        file.plant(post("spawn", BoardKind.RATING));

        file.plant(new BoardPosts.Post(
                "spawn", BoardKind.HONOURS, "world", 9.0d, 71.0d, 9.0d, 5, 0.28d, "", "#%place% %name%"));

        assertThat(file.all()).singleElement().satisfies(one -> {
            assertThat(one.board()).isEqualTo(BoardKind.HONOURS);
            assertThat(one.lines()).isEqualTo(5);
        });
    }

    @Test
    @DisplayName("what the operator wrote beside a post survives the next plant")
    void theoperatorsOwnWordsSurvive() throws IOException {
        BoardPosts file = posts();
        file.plant(post("spawn", BoardKind.RATING));
        Path written = folder.resolve(BoardPosts.FILE);
        Files.writeString(
                written,
                Files.readString(written, StandardCharsets.UTF_8) + "\nsomething-a-later-release-adds = true\n",
                StandardCharsets.UTF_8);

        file.plant(post("market", BoardKind.TIPS));

        assertThat(Files.readString(written, StandardCharsets.UTF_8))
                .describedAs("the file is loaded before it is written and saved back whole, so a plugin"
                        + " that plants a second board does not undo what the operator changed about the"
                        + " first")
                .contains("something-a-later-release-adds")
                .contains("spawn")
                .contains("market");
    }

    @Test
    @DisplayName("taking one down leaves the others standing")
    void uprootingLeavesTheRest() {
        BoardPosts file = posts();
        file.plant(post("spawn", BoardKind.RATING));
        file.plant(post("market", BoardKind.TIPS));

        assertThat(file.uproot("spawn")).isTrue();

        assertThat(file.all())
                .singleElement()
                .satisfies(one -> assertThat(one.id()).isEqualTo("market"));
    }

    @Test
    @DisplayName("taking down one that is not there is not a failure, it is a board already gone")
    void uprootingNothingIsNotAFailure() {
        assertThat(posts().uproot("spawn")).isFalse();
    }

    @Test
    @DisplayName("a post showing a board this release does not know costs that post and nothing else")
    void anunknownBoardCostsOnePost() throws IOException {
        Files.writeString(folder.resolve(BoardPosts.FILE), """
                posts {
                  broken { board = "popularity", world = "world" }
                  spawn { board = "rating", world = "world" }
                }
                """, StandardCharsets.UTF_8);

        BoardPosts file = posts();

        assertThat(file.all())
                .describedAs(
                        "an operator who mistyped one board should lose that sign and not every sign" + " they planted")
                .singleElement()
                .satisfies(one -> assertThat(one.id()).isEqualTo("spawn"));
        assertThat(said).hasSize(1);
        assertThat(said.getFirst()).contains("popularity");
    }
}
