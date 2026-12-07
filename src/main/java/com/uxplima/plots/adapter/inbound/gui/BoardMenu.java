package com.uxplima.plots.adapter.inbound.gui;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.application.Leaderboards;
import com.uxplima.plots.domain.board.BoardKind;
import com.uxplima.plots.domain.board.BoardRow;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.eval.PageRequest;
import com.uxplima.uxmlib.menu.eval.PagedResult;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

/**
 * The boards, which is {@code menus/board.conf}.
 *
 * <p>The third place a board reaches. A placeholder puts one line on a scoreboard and a command writes it
 * into chat, and neither of those is a thing a player browses: a chat list scrolls away and a scoreboard
 * holds three rows. A window holds a whole board, and a click on a line goes there.
 *
 * <p><b>It reads the snapshot and sorts nothing.</b> The boards are built by a timer on the async lane
 * because sorting every plot on the server is not a thing to do when somebody opens a window. What this
 * does is cut a page out of a list that already exists.
 *
 * <p>Which board is on screen is the engine's, carried the way the gallery carries its order, so the
 * button that walks the boards is a line in a file and not a branch here.
 */
@NullMarked
public final class BoardMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "board";

    /** The rows the window falls back to when its file names none. */
    public static final int ROWS = 6;

    /** The list a file pages through, and the one the board button names. */
    public static final String LIST = "plots:board";

    private static final String ACTION_VISIT = "plots:board-visit";

    private static final String CONDITION_EMPTY = "plots:board-empty";

    private static final String PLACEHOLDER_BOARD = "board_showing";

    /**
     * The four words a row writes.
     *
     * <p>Named here rather than on the vocabulary every other window shares, because a board row is not a
     * plot: it is a place, a name and a number that were worked out when the board was built, and looking
     * the plot up again would be the one thing this window exists not to do.
     */
    private static final String PLACEHOLDER_PLACE = "board_place";

    private static final String PLACEHOLDER_NAME = "board_name";
    private static final String PLACEHOLDER_VALUE = "board_value";
    private static final String PLACEHOLDER_PLOT = "board_plot";

    /** Followed by a board's id: true while that board is the one on screen. */
    private static final String PLACEHOLDER_ON = "board_on_";

    /** The filter a file sets to say which board it is showing. */
    private static final String FILTER_BOARD = "board";

    private final Windows windows;
    private final Leaderboards boards;
    private final PlotTravel travel;
    private final Scheduler scheduler;

    public BoardMenu(
            MenuBindings bindings, Windows windows, Leaderboards boards, PlotTravel travel, Scheduler scheduler) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.boards = Objects.requireNonNull(boards, "boards");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(bindings, "bindings");

        bindings.pagedList(LIST, this::page);
        bindings.action(ACTION_VISIT, this::visit);
        bindings.condition(
                CONDITION_EMPTY,
                (context, arguments) -> boards.top(showing(context)).isEmpty());
        bindings.placeholder(PLACEHOLDER_BOARD, context -> showing(context).id());
        // One switch per board, which the tab's glow reads, so the tab on screen stands out from the rest.
        for (BoardKind kind : BoardKind.values()) {
            bindings.placeholder(PLACEHOLDER_ON + kind.id(), context -> String.valueOf(showing(context) == kind));
        }
        bindings.placeholder(
                PLACEHOLDER_PLACE,
                context ->
                        rowOf(context).map(row -> String.valueOf(row.place())).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_NAME, context -> rowOf(context).map(BoardRow::name).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_VALUE,
                context -> rowOf(context).map(BoardRow::value).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_PLOT,
                context -> rowOf(context).map(row -> row.plot().toString()).orElse(""));
    }

    /** The row a tile is being drawn on, when it is being drawn on one. */
    private static Optional<BoardRow> rowOf(MenuContext context) {
        return context.entry().filter(BoardRow.class::isInstance).map(BoardRow.class::cast);
    }

    /** Show the boards to one player. */
    public void open(Player player) {
        Objects.requireNonNull(player, "player");
        windows.open(player, MENU, new Showing());
    }

    /** One page of whichever board the viewer has asked for. */
    private PagedResult<BoardRow> page(MenuContext context, PageRequest request) {
        BoardKind kind = kindOf(request).orElse(BoardKind.RATING);
        showingIn(context).ifPresent(state -> state.answered(kind));
        List<BoardRow> board = boards.top(kind);
        int from = Math.min(request.page() * request.size(), board.size());
        int to = Math.min(from + request.size(), board.size());
        return PagedResult.of(board.subList(from, to), board.size());
    }

    /**
     * Go and look at the build on the line that was clicked.
     *
     * <p>The window closes first, the same way the gallery does it: a player who has chosen a build has
     * finished with the list, and what they read next is a line about arriving.
     */
    private void visit(MenuActionContext context) {
        Player viewer = context.viewer();
        BoardRow row = context.entry(BoardRow.class);
        viewer.closeInventory();
        scheduler.async(() -> travel.goToPlot(viewer, row.plot()));
    }

    /**
     * Which board a file is asking for.
     *
     * <p>A name this plugin does not know leaves the board as it was rather than emptying the window: one
     * word in one file must never cost a player every row.
     */
    private static Optional<BoardKind> kindOf(PageRequest request) {
        return BoardKind.parse(request.filters().getOrDefault(FILTER_BOARD, ""));
    }

    /** Which board is on screen, for the tile that names it and the condition that asks if it is empty. */
    private static BoardKind showing(MenuContext context) {
        return showingIn(context).map(Showing::kind).orElse(BoardKind.RATING);
    }

    private static Optional<Showing> showingIn(MenuContext context) {
        return context.subjectRaw().filter(Showing.class::isInstance).map(Showing.class::cast);
    }

    /**
     * What the viewer is looking at.
     *
     * <p>The engine holds which page and which filters; this holds the one thing a file wants to write
     * about and the engine has no opinion on, which is the board the last draw actually read.
     */
    static final class Showing {

        private BoardKind kind = BoardKind.RATING;

        BoardKind kind() {
            return kind;
        }

        void answered(BoardKind drawn) {
            this.kind = drawn;
        }
    }
}
