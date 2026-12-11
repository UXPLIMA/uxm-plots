package com.uxplima.plots.adapter.inbound.gui;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.ViewingPlots;
import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.adapter.outbound.HallWords;
import com.uxplima.plots.adapter.outbound.SortWords;
import com.uxplima.plots.application.BrowseArchive;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.archive.HallQuery;
import com.uxplima.plots.domain.archive.HallSort;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.eval.PageRequest;
import com.uxplima.uxmlib.menu.eval.PagedResult;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * The hall of fame, which is {@code menus/hall.conf}.
 *
 * <p>Every contest the server has ever run, every place it gave out, and the build behind each one. It
 * reads the archive and nothing else, so a build is still here when the plot it stood on has been reset,
 * sold or given away, which is the whole reason the archive exists.
 *
 * <p>The same division as the gallery. The engine holds the page, the order and the filters; the window
 * file writes the buttons that move them; what is left here is what a file cannot answer.
 *
 * <p>Clicking a row takes a player to where the build stood. That is not the same as taking them to the
 * build: the ground has moved on, and the row says so with {@code hall_plot_held}. A viewing copy of what
 * was actually kept is a different thing and it is not this.
 */
@NullMarked
public final class HallOfFameMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "hall";

    /** The rows the hall falls back to when its file names none. */
    public static final int ROWS = 6;

    /** The list a file pages through, and the one every sort and filter button names. */
    public static final String LIST = "plots:hall";

    private static final String ACTION_VIEW = "plots:hall-view";
    private static final String ACTION_VISIT = "plots:hall-visit";

    private static final String CONDITION_EMPTY = "plots:hall-empty";
    private static final String CONDITION_STANDING = "plots:hall-standing";

    private static final String PLACEHOLDER_FOUND = "hall_found";
    private static final String PLACEHOLDER_SORT = "hall_sort";
    private static final String PLACEHOLDER_SORT_WORD = "hall_sort_word";

    /** The filters this window knows, by the name a file writes after the key. */
    private static final String FILTER_CONTEST = "contest";

    private static final String FILTER_SEARCH = "search";
    private static final String FILTER_WINNERS = "winners";

    /** What {@code winners} has to say to mean it. Anything else, including nothing, means every place. */
    private static final String YES = "true";

    private final Windows windows;
    private final BrowseArchive archive;
    private final HallWords words;
    private final PlotTravel travel;
    private final ViewingPlots viewing;
    private final Messages messages;
    private final Scheduler scheduler;

    public HallOfFameMenu(
            MenuBindings bindings,
            Windows windows,
            BrowseArchive archive,
            HallWords words,
            PlotTravel travel,
            ViewingPlots viewing,
            Messages messages,
            Scheduler scheduler) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.archive = Objects.requireNonNull(archive, "archive");
        this.words = Objects.requireNonNull(words, "words");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.viewing = Objects.requireNonNull(viewing, "viewing");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(bindings, "bindings");

        for (String name : words.names()) {
            bindings.placeholder(
                    name,
                    context ->
                            buildOf(context).map(build -> words.of(build, name)).orElse(""));
        }
        bindings.pagedList(LIST, this::page);
        bindings.action(ACTION_VIEW, this::view);
        bindings.action(ACTION_VISIT, this::visit);
        bindings.condition(
                CONDITION_EMPTY,
                (context, arguments) ->
                        browsing(context).map(state -> state.found() == 0).orElse(true));
        bindings.condition(
                CONDITION_STANDING,
                (context, arguments) -> buildOf(context)
                        .map(build -> !words.of(build, "hall_plot_held").isEmpty())
                        .orElse(false));
        bindings.placeholder(
                PLACEHOLDER_FOUND,
                context -> browsing(context)
                        .map(state -> String.valueOf(state.found()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_SORT, context -> browsing(context).map(Hall::sortId).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_SORT_WORD,
                context -> browsing(context)
                        .map(state -> SortWords.of(state.sort, messages, context.viewer()))
                        .orElse(""));
    }

    /** Show the hall of fame to one player. */
    public void open(Player player) {
        Objects.requireNonNull(player, "player");
        windows.open(player, MENU, new Hall());
    }

    /** What the viewer is looking at, which the engine carries between draws. */
    static final class Hall {

        private HallSort sort = HallSort.DEFAULT;
        private int found;

        void answered(HallSort order, int matched) {
            this.sort = order;
            this.found = matched;
        }

        int found() {
            return found;
        }

        String sortId() {
            return sort.id();
        }
    }

    /** One page of whatever the viewer has asked for. */
    private PagedResult<ArchivedBuild> page(MenuContext context, PageRequest request) {
        HallQuery query = queryOf(request);
        List<ArchivedBuild> matched = archive.run(query);
        browsing(context).ifPresent(state -> state.answered(query.sort(), matched.size()));

        int from = Math.min(request.page() * request.size(), matched.size());
        int to = Math.min(from + request.size(), matched.size());
        return PagedResult.of(matched.subList(from, to), matched.size());
    }

    /**
     * What the engine is carrying, read as a query.
     *
     * <p>An order this plugin does not know leaves the order as it was, the same as the gallery: one word
     * in one file must never empty a window.
     */
    static HallQuery queryOf(PageRequest request) {
        Map<String, String> filters = request.filters();
        return HallQuery.EVERYTHING
                .sortedBy(HallSort.parse(request.sort()).orElse(HallSort.DEFAULT))
                .inContest(filters.getOrDefault(FILTER_CONTEST, ""))
                .searchingFor(filters.getOrDefault(FILTER_SEARCH, ""))
                .winnersOnly(YES.equalsIgnoreCase(filters.getOrDefault(FILTER_WINNERS, "")));
    }

    /**
     * Go and stand where the build stood.
     *
     * <p>The ground, not the build. A plot that has been reset, sold or given away is somebody else's now,
     * and walking somebody into it under the impression that they are looking at last year's winner would
     * be worse than telling them the truth.
     */
    private void visit(MenuActionContext context) {
        Player viewer = context.viewer();
        ArchivedBuild build = context.entry(ArchivedBuild.class);
        viewer.closeInventory();
        if (words.of(build, "hall_plot_held").isEmpty()) {
            messages.send(viewer, Keys.MENU_HALL_GROUND_GONE);
            return;
        }
        scheduler.async(() -> travel.goToPlot(viewer, build.plot()));
    }

    /**
     * Put the build up and walk into it.
     *
     * <p>This is the one that shows what actually won. It reads a file and pastes a plot's worth of blocks,
     * so everything about it is off the region threads, and the player is told it is being put up rather
     * than left looking at a closed window wondering whether the click landed.
     *
     * <p>On a server with no viewing ground the window stays open: the refusal points at a right click, and a
     * window closed under the player sent them to reopen it first.
     */
    private void view(MenuActionContext context) {
        Player viewer = context.viewer();
        ArchivedBuild build = context.entry(ArchivedBuild.class);
        scheduler.async(() -> {
            if (viewing.usable() == 0) {
                viewing.show(viewer, build);
                return;
            }
            scheduler.entity(viewer, viewer::closeInventory);
            viewing.show(viewer, build);
        });
    }

    private static Optional<ArchivedBuild> buildOf(MenuContext context) {
        Object entry = context.entry().orElse(null);
        return entry instanceof ArchivedBuild build ? Optional.of(build) : Optional.empty();
    }

    private static Optional<Hall> browsing(MenuContext context) {
        return context.subjectRaw().filter(Hall.class::isInstance).map(Hall.class::cast);
    }
}
