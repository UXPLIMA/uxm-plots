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

@NullMarked
public final class HallOfFameMenu {

    public static final String MENU = "hall";

    public static final int ROWS = 6;

    public static final String LIST = "plots:hall";

    private static final String ACTION_VIEW = "plots:hall-view";
    private static final String ACTION_VISIT = "plots:hall-visit";

    private static final String CONDITION_EMPTY = "plots:hall-empty";
    private static final String CONDITION_STANDING = "plots:hall-standing";

    private static final String PLACEHOLDER_FOUND = "hall_found";
    private static final String PLACEHOLDER_SORT = "hall_sort";
    private static final String PLACEHOLDER_SORT_WORD = "hall_sort_word";

    private static final String FILTER_CONTEST = "contest";

    private static final String FILTER_SEARCH = "search";
    private static final String FILTER_WINNERS = "winners";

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

    public void open(Player player) {
        Objects.requireNonNull(player, "player");
        windows.open(player, MENU, new Hall());
    }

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

    private PagedResult<ArchivedBuild> page(MenuContext context, PageRequest request) {
        HallQuery query = queryOf(request);
        List<ArchivedBuild> matched = archive.run(query);
        browsing(context).ifPresent(state -> state.answered(query.sort(), matched.size()));

        int from = Math.min(request.page() * request.size(), matched.size());
        int to = Math.min(from + request.size(), matched.size());
        return PagedResult.of(matched.subList(from, to), matched.size());
    }

    static HallQuery queryOf(PageRequest request) {
        Map<String, String> filters = request.filters();
        return HallQuery.EVERYTHING
                .sortedBy(HallSort.parse(request.sort()).orElse(HallSort.DEFAULT))
                .inContest(filters.getOrDefault(FILTER_CONTEST, ""))
                .searchingFor(filters.getOrDefault(FILTER_SEARCH, ""))
                .winnersOnly(YES.equalsIgnoreCase(filters.getOrDefault(FILTER_WINNERS, "")));
    }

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
