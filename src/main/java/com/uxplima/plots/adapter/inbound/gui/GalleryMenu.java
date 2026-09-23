package com.uxplima.plots.adapter.inbound.gui;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.RandomVisit;
import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.adapter.outbound.SortWords;
import com.uxplima.plots.application.BrowsePlots;
import com.uxplima.plots.application.FeaturePlots;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.plots.domain.gallery.GalleryQuery;
import com.uxplima.plots.domain.gallery.GallerySort;
import com.uxplima.plots.domain.gallery.Showcase;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.eval.PageRequest;
import com.uxplima.uxmlib.menu.eval.PagedResult;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * The gallery, which is {@code menus/gallery.conf}.
 *
 * <p>Almost none of it is here, and that is the point. The engine holds which page a viewer is on, which
 * order they picked and which filters they set, and the window file writes the buttons that move all three
 * through {@code list-sort}, {@code list-filter} and {@code list-search}. An operator adds a button that
 * shows only redstone builds in one line of a file, and nothing in Java changes.
 *
 * <p>What is left is what a file cannot answer: which plots there are, what a filter word means, and what
 * happens when somebody clicks a build.
 *
 * <p>The orders the file offers are written in the file as well. Take one out of its {@code sorts} list and
 * the button never reaches it; name one this plugin does not know and the order is left as it was, because
 * one word in one file must never stop a window from opening.
 */
@NullMarked
public final class GalleryMenu {

    /** Go to a build nobody sent you to, which is the command's draw on a button. */
    private static final String ACTION_RANDOM = "plots:gallery-random";

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "gallery";

    /** The rows the gallery falls back to when its file names none. */
    public static final int ROWS = 6;

    /** The list a file pages through, and the one every sort and filter button names. */
    public static final String LIST = "plots:gallery";

    /**
     * The two rows drawn above the ranking, each its own list.
     *
     * <p>Two lists and not one, and neither of them is {@link #LIST}. A window file draws them in their
     * own slots with their own words, and the sort and filter buttons cannot reach them because they name
     * the ranking. That is what makes the separation a fact about the code rather than a promise in a
     * document: nothing a player pays for can arrive in the list the ranking pages through.
     */
    public static final String PINNED = "plots:gallery-pinned";

    public static final String SPONSORED = "plots:gallery-sponsored";

    private static final String ACTION_VISIT = "plots:gallery-visit";
    private static final String ACTION_PANEL = "plots:gallery-panel";

    private static final String CONDITION_EMPTY = "plots:gallery-empty";

    private static final String PLACEHOLDER_FOUND = "gallery_found";
    private static final String PLACEHOLDER_SORT = "gallery_sort";
    private static final String PLACEHOLDER_SORT_WORD = "gallery_sort_word";

    /** The filters a file may set on the list, by the name it writes after the key. */
    private static final String FILTER_WORLD = "world";

    private static final String FILTER_TAG = "tag";
    private static final String FILTER_SEARCH = "search";
    private static final String FILTER_UNRATED = "unrated";

    /** What {@code unrated} has to say to mean it. Anything else, including nothing, means every plot. */
    private static final String YES = "true";

    /** How a tag filter holding several is cut. A comma, with any spaces around it. */
    private static final Pattern TAGS = Pattern.compile("\\s*,\\s*");

    private final Windows windows;
    private final BrowsePlots browse;
    private final PlotTravel travel;
    private final PanelOpener panel;
    private final Scheduler scheduler;
    private final Supplier<PluginSettings.RatingRules> rating;
    private final FeaturePlots featuring;

    public GalleryMenu(
            MenuBindings bindings,
            Windows windows,
            BrowsePlots browse,
            PlotTravel travel,
            PanelOpener panel,
            Scheduler scheduler,
            Supplier<PluginSettings.RatingRules> rating,
            FeaturePlots featuring,
            RandomVisit randomVisit,
            Messages messages) {
        Messages words = Objects.requireNonNull(messages, "messages");
        RandomVisit drawing = Objects.requireNonNull(randomVisit, "randomVisit");
        this.windows = Objects.requireNonNull(windows, "windows");
        this.browse = Objects.requireNonNull(browse, "browse");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.panel = Objects.requireNonNull(panel, "panel");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.rating = Objects.requireNonNull(rating, "rating");
        this.featuring = Objects.requireNonNull(featuring, "featuring");
        Objects.requireNonNull(bindings, "bindings");
        // Requirement 41's button. The draw is the command's own, so both doors send a player to the same kind
        // of build and leave out the same ones.
        bindings.action(ACTION_RANDOM, context -> {
            context.viewer().closeInventory();
            drawing.send(context.viewer());
        });

        bindings.pagedList(LIST, this::page);
        bindings.pagedList(PINNED, (context, request) -> rowOf(Showcase.PINNED, request));
        bindings.pagedList(SPONSORED, (context, request) -> rowOf(Showcase.SPONSORED, request));
        bindings.action(ACTION_VISIT, this::visit);
        bindings.action(ACTION_PANEL, this::openPanel);
        bindings.condition(
                CONDITION_EMPTY,
                (context, arguments) ->
                        browsing(context).map(state -> state.found() == 0).orElse(true));
        bindings.placeholder(
                PLACEHOLDER_FOUND,
                context -> browsing(context)
                        .map(state -> String.valueOf(state.found()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_SORT,
                context -> browsing(context).map(state -> state.sort().id()).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_SORT_WORD,
                context -> browsing(context)
                        .map(state -> SortWords.of(state.sort(), words, context.viewer()))
                        .orElse(""));
    }

    /** Show the gallery to one player. */
    public void open(Player player) {
        Objects.requireNonNull(player, "player");
        windows.open(player, MENU, new Browsing());
    }

    /**
     * One page of whatever the viewer has asked for.
     *
     * <p>The whole match is worked out and then cut to a page, rather than asked for a page at a time. The
     * cards are in memory and the order depends on a trending score that no store could sort by, so there
     * is nothing to push down: slicing here is the cheap half of work that has to happen anyway.
     */
    private PagedResult<GalleryCard> page(MenuContext context, PageRequest request) {
        PluginSettings.RatingRules rules = rating.get();
        GalleryQuery query = queryOf(request);
        List<GalleryCard> matched = browse.run(query, rules.confidenceVotes(), rules.confidenceAverage());
        browsing(context).ifPresent(state -> state.answered(query.sort(), matched.size()));

        int from = Math.min(request.page() * request.size(), matched.size());
        int to = Math.min(from + request.size(), matched.size());
        return PagedResult.of(matched.subList(from, to), matched.size());
    }

    /**
     * One of the two rows above the ranking.
     *
     * <p>It reads its own store and never the ranking's. Nothing a query says reaches it: a filter, a
     * sort or a search button names the ranking's list and there is no path from any of them to here.
     *
     * <p>The sponsored row is shuffled on every draw, which is why the dice are handed in.
     */
    private PagedResult<GalleryCard> rowOf(Showcase which, PageRequest request) {
        List<GalleryCard> showing = featuring.row(which, ThreadLocalRandom.current()::nextDouble);
        int from = Math.min(request.page() * request.size(), showing.size());
        int to = Math.min(from + request.size(), showing.size());
        return PagedResult.of(showing.subList(from, to), showing.size());
    }

    /**
     * What the engine is carrying, read as a query.
     *
     * <p>Every word here came out of a file an operator wrote. A sort this plugin does not know, a tag that
     * is not a tag and a world that does not exist all leave that part of the query alone rather than
     * emptying the gallery: a typo in a window file should cost one button, not every row.
     */
    static GalleryQuery queryOf(PageRequest request) {
        Map<String, String> filters = request.filters();
        GalleryQuery query = GalleryQuery.EVERYTHING
                .sortedBy(GallerySort.parse(request.sort()).orElse(GallerySort.DEFAULT))
                .searchingFor(filters.getOrDefault(FILTER_SEARCH, ""))
                .unratedOnly(YES.equalsIgnoreCase(filters.getOrDefault(FILTER_UNRATED, "")));
        String world = filters.get(FILTER_WORLD);
        if (world != null && !world.isBlank()) {
            query = query.inWorld(world);
        }
        for (PlotTag tag : tagsIn(filters.getOrDefault(FILTER_TAG, ""))) {
            query = query.togglingTag(tag);
        }
        return query;
    }

    /** Every tag a filter names, which is one word or several separated by commas. */
    private static Set<PlotTag> tagsIn(String written) {
        if (written.isBlank()) {
            return Set.of();
        }
        Set<PlotTag> found = new LinkedHashSet<>();
        TAGS.splitAsStream(written.trim()).forEach(word -> PlotTag.parse(word).ifPresent(found::add));
        return found;
    }

    /**
     * Go and look at the build that was clicked.
     *
     * <p>The window closes first. A player who has chosen a plot has finished with the gallery, and what
     * they read next is a line about arriving that they would otherwise read from behind a window.
     */
    private void visit(MenuActionContext context) {
        Player viewer = context.viewer();
        GalleryCard card = context.entry(GalleryCard.class);
        viewer.closeInventory();
        scheduler.async(() -> travel.goToPlot(viewer, card.id()));
    }

    /** Read the plot the row is about without going there. */
    private void openPanel(MenuActionContext context) {
        panel.open(context.viewer(), context.entry(GalleryCard.class).id());
    }

    private static Optional<Browsing> browsing(MenuContext context) {
        return context.subjectRaw().filter(Browsing.class::isInstance).map(Browsing.class::cast);
    }
}
