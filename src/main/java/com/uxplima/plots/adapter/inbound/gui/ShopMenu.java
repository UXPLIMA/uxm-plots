package com.uxplima.plots.adapter.inbound.gui;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Shop;
import com.uxplima.plots.adapter.outbound.EntryWords;
import com.uxplima.plots.adapter.outbound.ShopWords;
import com.uxplima.plots.application.SetPersonality;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.eval.PageRequest;
import com.uxplima.uxmlib.menu.eval.PagedResult;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The shop, which is {@code menus/shop.conf}.
 *
 * <p><b>It takes no money.</b> A click here calls the same till the command calls, and the till is the one
 * place the ordering lives: the money moves, and only then is the unlock written. A window that charged a
 * wallet itself would be a second copy of that ordering, and the copy that drifts is the one that gives
 * stock away.
 *
 * <p>The rows are worked out when the window is drawn rather than when it opens, so the thing somebody has
 * just bought reads as theirs on the very next draw without anybody reopening anything.
 *
 * <p>A window opened while standing on a plot carries that plot, and the use button puts what was clicked
 * on it. Opened anywhere else it is a catalogue to read and buy from, and the use button is not drawn.
 */
@NullMarked
public final class ShopMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "shop";

    /** The rows the shop falls back to when its file names none. */
    public static final int ROWS = 6;

    /** The list a file pages through, and the one every filter button names. */
    public static final String LIST = "plots:shop";

    private static final String ACTION_BUY = "plots:shop-buy";
    private static final String ACTION_USE = "plots:shop-use";

    /** The panel's way in: the shop, over the plot the panel is about, so a right click dresses that plot. */
    private static final String ACTION_OPEN_OVER = "plots:shop-window";

    private static final String CONDITION_EMPTY = "plots:shop-empty";
    private static final String CONDITION_BUYABLE = "plots:shop-buyable";
    private static final String CONDITION_USABLE = "plots:shop-usable";
    private static final String CONDITION_ON_A_PLOT = "plots:shop-on-a-plot";

    private static final String PLACEHOLDER_KIND = "shop_showing";
    private static final String PLACEHOLDER_SHELF = "shop_shelf";
    private static final String PLACEHOLDER_ROW = "shop_row";

    /** Followed by a shelf's kind: true while that shelf is the one on screen. */
    private static final String PLACEHOLDER_ON = "shop_on_";

    private static final String PLACEHOLDER_COST = "shop_cost";
    private static final String PLACEHOLDER_STANDING = "shop_standing";

    /** The filter a file sets to say which catalogue it is showing. */
    private static final String FILTER_KIND = "kind";

    /**
     * What each viewer bought since their page was last read, as {@code kind:id}.
     *
     * <p>The engine redraws the rows it already holds on a refresh rather than asking for them again, so a
     * tile bought a moment ago still read "for sale" until the window was opened again. A row read through
     * {@link #rowOf} is drawn as theirs when it is in here, and the next page read starts the set again.
     */
    private final java.util.Map<java.util.UUID, java.util.Set<String>> bought =
            new java.util.concurrent.ConcurrentHashMap<>();

    private final Windows windows;
    private final Shop shop;
    private final SetPersonality feel;
    private final Messages messages;
    private final Scheduler scheduler;

    public ShopMenu(
            MenuBindings bindings,
            Windows windows,
            Shop shop,
            ShopWords words,
            SetPersonality feel,
            Messages messages,
            Scheduler scheduler) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.shop = Objects.requireNonNull(shop, "shop");
        Objects.requireNonNull(words, "words");
        this.feel = Objects.requireNonNull(feel, "feel");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(bindings, "bindings");

        for (String name : words.names()) {
            bindings.placeholder(
                    name,
                    context -> rowOf(context)
                            .map(row -> EntryWords.of(words.of(row, name), messages, context.viewer()))
                            .orElse(""));
        }
        bindings.pagedList(LIST, this::page);
        bindings.action(ACTION_BUY, this::buy);
        bindings.action(ACTION_USE, this::use);
        bindings.action(
                ACTION_OPEN_OVER,
                context -> context.context()
                        .subjectRaw()
                        .filter(PlotId.class::isInstance)
                        .map(PlotId.class::cast)
                        .ifPresent(plot -> open(context.viewer(), plot)));
        bindings.condition(
                CONDITION_EMPTY,
                (context, arguments) ->
                        shopping(context).map(state -> state.found() == 0).orElse(true));
        bindings.condition(
                CONDITION_BUYABLE,
                (context, arguments) -> rowOf(context).map(Shop.Row::buyable).orElse(false));
        bindings.condition(
                CONDITION_USABLE,
                (context, arguments) -> rowOf(context).map(Shop.Row::usable).orElse(false));
        bindings.condition(CONDITION_ON_A_PLOT, (context, arguments) -> plotOf(context) != null);
        // In the reader's language. shop_price and shop_state stay the raw price and the raw word, for an
        // operator's own line; the window said "You free" and "Costs" with nothing after it.
        bindings.placeholder(
                PLACEHOLDER_COST,
                context ->
                        rowOf(context).map(row -> costOf(context.viewer(), row)).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_STANDING,
                context -> rowOf(context)
                        .map(row -> said(context.viewer(), standingOf(row)))
                        .orElse(""));
        // The shelf a row sits on, in the reader's words: the title of that shelf's tab. A row's crumb read its
        // id, "otherside", which is what to type and not what it is.
        // Which words a row is drawn with. Something they may already use has no price to read and nothing to
        // buy, so its tile says what a click does for it instead.
        bindings.placeholder(
                PLACEHOLDER_ROW,
                context -> rowOf(context)
                        .map(row -> rowWords(row, plotOf(context) != null))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_SHELF,
                context -> rowOf(context)
                        .map(row -> shelfOf(context.viewer(), row.kind()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_KIND,
                context -> shopping(context).map(state -> state.kind()).orElse(""));
        // One switch per shelf, which the tab's glow reads, so the shelf on screen stands out from the rest.
        // The shelves are the kinds this release sells, which a file cannot add to, so they are known here.
        for (String kind : shop.kinds()) {
            bindings.placeholder(
                    PLACEHOLDER_ON + kind,
                    context -> String.valueOf(shopping(context)
                            .map(state -> state.kind().equals(kind))
                            .orElse(false)));
        }
    }

    /**
     * What the viewer is looking at, which the engine carries between draws.
     *
     * <p>The same shape the gallery uses. The engine holds which page and which filters; this holds the
     * two things a file wants to write about and the engine has no opinion on: the plot the window was
     * opened over, and what the last draw found.
     */
    static final class Shopping {

        private final @Nullable PlotId plot;
        private String kind = Kind.MUSIC.id();
        private int found;

        Shopping(@Nullable PlotId plot) {
            this.plot = plot;
        }

        void answered(String showing, int rows) {
            this.kind = showing;
            this.found = rows;
        }

        @Nullable PlotId plot() {
            return plot;
        }

        String kind() {
            return kind;
        }

        int found() {
            return found;
        }
    }

    /**
     * Show the shop, about the plot they are standing on when they are standing on one.
     *
     * @param plot where they are, or null when they are not on a plot of their own
     */
    public void open(Player player, @Nullable PlotId plot) {
        Objects.requireNonNull(player, "player");
        windows.open(player, MENU, new Shopping(plot));
    }

    /** One page of one catalogue, as this viewer stands to it right now. */
    private PagedResult<Shop.Row> page(MenuContext context, PageRequest request) {
        String kind = kindOf(request);
        List<Shop.Row> rows = shop.rows(context.viewer(), kind);
        bought.remove(context.viewer().getUniqueId());
        shopping(context).ifPresent(state -> state.answered(kind, rows.size()));

        int from = Math.min(request.page() * request.size(), rows.size());
        int to = Math.min(from + request.size(), rows.size());
        return PagedResult.of(rows.subList(from, to), rows.size());
    }

    /**
     * Buy what was clicked, through the till.
     *
     * <p>Nothing about money happens here. The till reads the price, asks the wallet and writes the unlock
     * in that order, and it is the same till the command uses, so there is one ordering on the server and
     * not two.
     */
    private void buy(MenuActionContext context) {
        Player shopper = context.viewer();
        Shop.Row row = drawn(shopper, context.entry(Shop.Row.class));
        // A row they have is put on the plot by the same click that would have bought it, which is what its
        // tile says the click does.
        if (row.usable() && placedHere(row) && plotOf(context.context()) != null) {
            use(context);
            return;
        }
        // A row they may already use and cannot buy: free to all, or given by a node. The till would call it
        // "not something you can buy", which reads as a refusal of something they already have.
        if (!row.buyable() && !row.owned() && row.usable()) {
            messages.send(
                    shopper,
                    Keys.SHOP_ALREADY_USABLE,
                    com.uxplima.uxmlib.text.Text.placeholder(
                            "word", EntryWords.of(row.entry().word(), messages, shopper)));
            return;
        }
        // Redrawn once it is theirs, so the tile reads "yours" without the window being opened again.
        var control = context.control();
        scheduler.async(() -> shop.buy(shopper, row.kind(), row.entry().id(), () -> {
            bought.computeIfAbsent(shopper.getUniqueId(), viewer -> java.util.concurrent.ConcurrentHashMap.newKeySet())
                    .add(keyOf(row));
            scheduler.entity(shopper, control::refresh);
        }));
    }

    /** What a row costs, in words when there is no price to show. */
    private String costOf(Player viewer, Shop.Row row) {
        if (row.entry().costs().isPresent()) {
            return com.uxplima.plots.adapter.outbound.ReadableMoney.of(
                    row.entry().costs().get(), messages, viewer);
        }
        return said(viewer, row.entry().freeToAll() ? Keys.MENU_SHOP_COST_FREE : Keys.MENU_SHOP_COST_NONE);
    }

    static String rowWords(Shop.Row row, boolean overAPlot) {
        if (row.usable()) {
            if (!placedHere(row)) {
                return "kept";
            }
            return overAPlot ? "have" : "away";
        }
        return row.buyable() ? "buy" : "locked";
    }

    /** Whether this window puts a row on a plot: the four a plot is felt by, and not a floor or a wall. */
    private static boolean placedHere(Shop.Row row) {
        return Kind.parse(row.kind()).isPresent();
    }

    static Keys standingOf(Shop.Row row) {
        return switch (row.state()) {
            case "owned" -> Keys.MENU_SHOP_STANDING_OWNED;
            case "granted" -> Keys.MENU_SHOP_STANDING_GRANTED;
            case "free" -> Keys.MENU_SHOP_STANDING_FREE;
            case "for-sale" -> Keys.MENU_SHOP_STANDING_FOR_SALE;
            default -> Keys.MENU_SHOP_STANDING_LOCKED;
        };
    }

    /** The title of a shelf's tab, or nothing for a shelf the message files have no tab for. */
    private String shelfOf(Player viewer, String kind) {
        String path = "menu.shop." + kind + ".title";
        String word = EntryWords.of("@" + path, messages, viewer);
        return word.equals(path) ? "" : word;
    }

    private String said(Player viewer, Keys key) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(messages.render(viewer, key));
    }

    /** Put what was clicked on the plot the window was opened on. */
    private void use(MenuActionContext context) {
        Player shopper = context.viewer();
        Shop.Row row = context.entry(Shop.Row.class);
        PlotId plot = plotOf(context.context());
        if (plot == null) {
            messages.send(shopper, Keys.SHOP_NOT_ON_A_PLOT);
            return;
        }
        // Only the four the shop started with go on a plot from here. A floor is laid with its own verb
        // over the ground it belongs to, and a button that pretended otherwise would be a button that
        // reports a change nothing made.
        Kind feeling = Kind.parse(row.kind()).orElse(null);
        if (feeling == null) {
            messages.send(
                    shopper, Keys.SHOP_USED_ELSEWHERE, com.uxplima.uxmlib.text.Text.placeholder("kind", row.kind()));
            return;
        }
        scheduler.async(() -> {
            SetPersonality.Outcome outcome =
                    feel.set(shopper.getUniqueId(), plot, feeling, row.entry().id());
            if (outcome instanceof SetPersonality.Outcome.Changed) {
                // In the shopper's words, as the command says it: the kind and the entry's own name, not the
                // ids the catalogue files them under ("this plot's hologram is billboard").
                messages.send(
                        shopper,
                        Keys.PLOT_FEEL_SET,
                        com.uxplima.uxmlib.text.Text.placeholder(
                                "kind", com.uxplima.plots.adapter.outbound.KindWords.of(feeling, messages, shopper)),
                        com.uxplima.uxmlib.text.Text.placeholder(
                                "choice",
                                com.uxplima.plots.adapter.outbound.EntryWords.of(
                                        row.entry().word(), messages, shopper)));
            } else if (outcome instanceof SetPersonality.Outcome.NotAllowed) {
                messages.send(shopper, Keys.PLOT_NOT_YOURS_TO_SET);
            } else if (outcome instanceof SetPersonality.Outcome.NotOnOffer) {
                messages.send(
                        shopper,
                        Keys.PLOT_FEEL_NOT_ON_OFFER,
                        com.uxplima.uxmlib.text.Text.placeholder("kind", row.kind()),
                        com.uxplima.uxmlib.text.Text.placeholder(
                                "input", row.entry().id()));
            }
        });
    }

    /**
     * Which catalogue a file is showing, which it says with a filter.
     *
     * <p>A kind this plugin does not know shows the discs rather than nothing, the same way a sort it does
     * not know leaves the order alone: one word in one file must never empty a window.
     */
    static String kindOf(PageRequest request) {
        String written = request.filters().getOrDefault(FILTER_KIND, "").trim();
        return written.isEmpty() ? Kind.MUSIC.id() : written.toLowerCase(java.util.Locale.ROOT);
    }

    private static Optional<Shopping> shopping(MenuContext context) {
        return context.subjectRaw().filter(Shopping.class::isInstance).map(Shopping.class::cast);
    }

    private Optional<Shop.Row> rowOf(MenuContext context) {
        Object entry = context.entry().orElse(null);
        return entry instanceof Shop.Row row ? Optional.of(drawn(context.viewer(), row)) : Optional.empty();
    }

    /** A row as it stands now: theirs when they bought it since the page was read. */
    private Shop.Row drawn(Player viewer, Shop.Row row) {
        java.util.Set<String> since = bought.get(viewer.getUniqueId());
        return since != null && since.contains(keyOf(row)) ? new Shop.Row(row.entry(), true, row.granted()) : row;
    }

    private static String keyOf(Shop.Row row) {
        return row.kind() + ":" + row.entry().id();
    }

    private static @Nullable PlotId plotOf(MenuContext context) {
        return shopping(context).map(Shopping::plot).orElse(null);
    }
}
