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

@NullMarked
public final class ShopMenu {

    public static final String MENU = "shop";

    public static final int ROWS = 6;

    public static final String LIST = "plots:shop";

    private static final String ACTION_BUY = "plots:shop-buy";
    private static final String ACTION_USE = "plots:shop-use";

    private static final String ACTION_OPEN_OVER = "plots:shop-window";

    private static final String CONDITION_EMPTY = "plots:shop-empty";
    private static final String CONDITION_BUYABLE = "plots:shop-buyable";
    private static final String CONDITION_USABLE = "plots:shop-usable";
    private static final String CONDITION_ON_A_PLOT = "plots:shop-on-a-plot";

    private static final String PLACEHOLDER_KIND = "shop_showing";
    private static final String PLACEHOLDER_SHELF = "shop_shelf";
    private static final String PLACEHOLDER_ROW = "shop_row";

    private static final String PLACEHOLDER_ON = "shop_on_";

    private static final String PLACEHOLDER_COST = "shop_cost";
    private static final String PLACEHOLDER_STANDING = "shop_standing";

    private static final String FILTER_KIND = "kind";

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
        bindings.placeholder(
                PLACEHOLDER_COST,
                context ->
                        rowOf(context).map(row -> costOf(context.viewer(), row)).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_STANDING,
                context -> rowOf(context)
                        .map(row -> said(context.viewer(), standingOf(row)))
                        .orElse(""));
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
        for (String kind : shop.kinds()) {
            bindings.placeholder(
                    PLACEHOLDER_ON + kind,
                    context -> String.valueOf(shopping(context)
                            .map(state -> state.kind().equals(kind))
                            .orElse(false)));
        }
    }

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

    public void open(Player player, @Nullable PlotId plot) {
        Objects.requireNonNull(player, "player");
        windows.open(player, MENU, new Shopping(plot));
    }

    private PagedResult<Shop.Row> page(MenuContext context, PageRequest request) {
        String kind = kindOf(request);
        List<Shop.Row> rows = shop.rows(context.viewer(), kind);
        bought.remove(context.viewer().getUniqueId());
        shopping(context).ifPresent(state -> state.answered(kind, rows.size()));

        int from = Math.min(request.page() * request.size(), rows.size());
        int to = Math.min(from + request.size(), rows.size());
        return PagedResult.of(rows.subList(from, to), rows.size());
    }

    private void buy(MenuActionContext context) {
        Player shopper = context.viewer();
        Shop.Row row = drawn(shopper, context.entry(Shop.Row.class));
        if (row.usable() && placedHere(row) && plotOf(context.context()) != null) {
            use(context);
            return;
        }
        if (!row.buyable() && !row.owned() && row.usable()) {
            messages.send(
                    shopper,
                    Keys.SHOP_ALREADY_USABLE,
                    com.uxplima.uxmlib.text.Text.placeholder(
                            "word", EntryWords.of(row.entry().word(), messages, shopper)));
            return;
        }
        var control = context.control();
        scheduler.async(() -> shop.buy(shopper, row.kind(), row.entry().id(), () -> {
            bought.computeIfAbsent(shopper.getUniqueId(), viewer -> java.util.concurrent.ConcurrentHashMap.newKeySet())
                    .add(keyOf(row));
            scheduler.entity(shopper, control::refresh);
        }));
    }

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

    private String shelfOf(Player viewer, String kind) {
        String path = "menu.shop." + kind + ".title";
        String word = EntryWords.of("@" + path, messages, viewer);
        return word.equals(path) ? "" : word;
    }

    private String said(Player viewer, Keys key) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(messages.render(viewer, key));
    }

    private void use(MenuActionContext context) {
        Player shopper = context.viewer();
        Shop.Row row = context.entry(Shop.Row.class);
        PlotId plot = plotOf(context.context());
        if (plot == null) {
            messages.send(shopper, Keys.SHOP_NOT_ON_A_PLOT);
            return;
        }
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
