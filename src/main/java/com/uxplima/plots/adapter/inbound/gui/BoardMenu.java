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

@NullMarked
public final class BoardMenu {

    public static final String MENU = "board";

    public static final int ROWS = 6;

    public static final String LIST = "plots:board";

    private static final String ACTION_VISIT = "plots:board-visit";

    private static final String CONDITION_EMPTY = "plots:board-empty";

    private static final String PLACEHOLDER_BOARD = "board_showing";

    private static final String PLACEHOLDER_PLACE = "board_place";

    private static final String PLACEHOLDER_NAME = "board_name";
    private static final String PLACEHOLDER_VALUE = "board_value";
    private static final String PLACEHOLDER_PLOT = "board_plot";

    private static final String PLACEHOLDER_ON = "board_on_";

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

    private static Optional<BoardRow> rowOf(MenuContext context) {
        return context.entry().filter(BoardRow.class::isInstance).map(BoardRow.class::cast);
    }

    public void open(Player player) {
        Objects.requireNonNull(player, "player");
        windows.open(player, MENU, new Showing());
    }

    private PagedResult<BoardRow> page(MenuContext context, PageRequest request) {
        BoardKind kind = kindOf(request).orElse(BoardKind.RATING);
        showingIn(context).ifPresent(state -> state.answered(kind));
        List<BoardRow> board = boards.top(kind);
        int from = Math.min(request.page() * request.size(), board.size());
        int to = Math.min(from + request.size(), board.size());
        return PagedResult.of(board.subList(from, to), board.size());
    }

    private void visit(MenuActionContext context) {
        Player viewer = context.viewer();
        BoardRow row = context.entry(BoardRow.class);
        viewer.closeInventory();
        scheduler.async(() -> travel.goToPlot(viewer, row.plot()));
    }

    private static Optional<BoardKind> kindOf(PageRequest request) {
        return BoardKind.parse(request.filters().getOrDefault(FILTER_BOARD, ""));
    }

    private static BoardKind showing(MenuContext context) {
        return showingIn(context).map(Showing::kind).orElse(BoardKind.RATING);
    }

    private static Optional<Showing> showingIn(MenuContext context) {
        return context.subjectRaw().filter(Showing.class::isInstance).map(Showing.class::cast);
    }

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
