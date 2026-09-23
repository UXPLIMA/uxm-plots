package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.OfflinePlayer;

import com.uxplima.plots.adapter.inbound.Standing;
import com.uxplima.plots.application.Leaderboards;
import com.uxplima.plots.application.port.PlotLimits;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.board.BoardKind;
import com.uxplima.plots.domain.board.BoardRow;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * What a scoreboard reads about the player looking at it, and about the boards.
 *
 * <p>A placeholder is read several times a second by every scoreboard on the server, and it is read by operators
 * who wrote it by hand. Two things matter above the numbers: a name nobody knows comes back as null, so the typo
 * stays visible in the text, and a place further down a board than there are plots comes back empty, so a
 * scoreboard written for ten lines on a server with three shows three and not seven broken lines.
 */
final class PlotPlaceholdersTest {

    private static final PlotId HERE = PlotId.of("creative", 2, 1);

    private final UUID owner = UUID.randomUUID();
    private final UUID visitor = UUID.randomUUID();
    private final Map<UUID, PlotId> standingAt = new java.util.HashMap<>();
    private final Map<UUID, Integer> caps = new java.util.HashMap<>();

    private PlotPlaceholders placeholders;

    @BeforeEach
    void setUp() {
        PlotRepository plots = Mockito.mock(PlotRepository.class);
        Mockito.when(plots.find(Mockito.any())).thenReturn(Optional.of(Plot.claimedBy(HERE, owner, Instant.EPOCH)));
        Mockito.when(plots.countEverywhere(owner)).thenReturn(3);
        Mockito.when(plots.countIn(owner, "creative")).thenReturn(2);
        PlotLimits limits = Mockito.mock(PlotLimits.class);
        Mockito.when(limits.everywhere(Mockito.any())).thenAnswer(asked -> caps.getOrDefault(asked.getArgument(0), 0));
        PlotWords words = Mockito.mock(PlotWords.class);
        Mockito.when(words.names()).thenReturn(List.of("plot_id"));
        Mockito.when(words.of(Mockito.any(PlotId.class), Mockito.eq("plot_id")))
                .thenAnswer(asked -> asked.getArgument(0).toString());
        Leaderboards boards = Mockito.mock(Leaderboards.class);
        Mockito.when(boards.at(Mockito.any(), Mockito.anyInt())).thenReturn(Optional.empty());
        Mockito.when(boards.at(BoardKind.RATING, 1))
                .thenReturn(Optional.of(new BoardRow(1, HERE, "Lighthouse", "4.8")));
        Standing standing = Mockito.mock(Standing.class);
        Mockito.when(standing.at(Mockito.any()))
                .thenAnswer(asked -> Optional.ofNullable(standingAt.get(asked.<UUID>getArgument(0))));
        placeholders = new PlotPlaceholders(words, standing, plots, limits, boards, Mockito.mock(ContestWords.class));
    }

    @Test
    @DisplayName("the owner standing on their plot reads what they hold, here and everywhere, and that it is theirs")
    void theOwnerReadsTheirOwn() {
        standingAt.put(owner, HERE);
        caps.put(owner, 5);

        assertThat(ask(owner, "owned")).isEqualTo("3");
        assertThat(ask(owner, "owned_here")).isEqualTo("2");
        assertThat(ask(owner, "limit")).isEqualTo("5");
        assertThat(ask(owner, "in_plot")).isEqualTo("true");
        assertThat(ask(owner, "is_owner")).isEqualTo("true");
        assertThat(ask(owner, "PLOT_ID"))
                .describedAs("read whatever case the operator wrote it in")
                .isEqualTo("creative:2;1");
    }

    @Test
    @DisplayName("a visitor on the road owns nothing here, is on no plot, and has no cap to read")
    void aVisitorOnTheRoad() {
        assertThat(ask(visitor, "in_plot")).isEqualTo("false");
        assertThat(ask(visitor, "is_owner")).isEqualTo("false");
        assertThat(ask(visitor, "owned_here"))
                .describedAs("off a plot there is no world to count in")
                .isEmpty();
        assertThat(ask(visitor, "limit"))
                .describedAs("uncapped reads as nothing, never as a limit of nought")
                .isEmpty();
        assertThat(ask(visitor, "plot_id")).isEmpty();
    }

    @Test
    @DisplayName("a visitor standing on somebody else's plot is in a plot and does not own it")
    void aVisitorOnAPlot() {
        standingAt.put(visitor, HERE);

        assertThat(ask(visitor, "in_plot")).isEqualTo("true");
        assertThat(ask(visitor, "is_owner")).isEqualTo("false");
    }

    @Test
    @DisplayName("a board line is read by place, and a place past the end or a line written wrongly is empty")
    void theBoards() {
        assertThat(ask(owner, "board_rating_1_name")).isEqualTo("Lighthouse");
        assertThat(ask(owner, "board_rating_1_value")).isEqualTo("4.8");
        assertThat(ask(owner, "board_rating_1_plot")).isEqualTo("creative:2;1");
        assertThat(ask(owner, "board_rating_9_name"))
                .describedAs("a scoreboard written for more lines than there are plots")
                .isEmpty();
        assertThat(ask(owner, "board_rating_first_name")).isEmpty();
        assertThat(ask(owner, "board_nonsense_1_name")).isEmpty();
        assertThat(ask(owner, "board_rating_1")).isEmpty();
        assertThat(ask(owner, "board_rating_1_colour")).isEmpty();
    }

    @Test
    @DisplayName("a name nobody knows comes back as null, so the typo stays in the text for the operator to see")
    void aTypoIsLeftVisible() {
        assertThat(ask(owner, "ownd")).isNull();
        assertThat(placeholders.onRequest(null, "owned"))
                .describedAs("nobody asked, so there is nobody to answer about")
                .isNull();
    }

    private @Nullable String ask(UUID player, String parameter) {
        OfflinePlayer asking = Mockito.mock(OfflinePlayer.class);
        Mockito.when(asking.getUniqueId()).thenReturn(player);
        return placeholders.onRequest(asking, parameter);
    }
}
