package com.uxplima.plots.adapter.inbound.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlotRents;
import com.uxplima.plots.adapter.inbound.command.PlotSales;
import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.adapter.outbound.ReadableLengths;
import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.sale.ForRent;
import com.uxplima.plots.domain.sale.ForSale;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * The plots for sale and the plots to rent, laid out by {@code menus/market.conf}.
 *
 * <p>The market was two chat lists of plot ids, which told a player what they could have and gave them no way
 * to reach it but to type the id back. Each row here is named the way the plot is named everywhere else, a
 * left click goes there and a right click buys or rents it, through the same two the commands use, so a
 * refusal reads the same from either door.
 */
@NullMarked
public final class MarketMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "market";

    /** The rows the window falls back to when its file names none. */
    public static final int ROWS = 6;

    /** The list a file pages through. */
    public static final String LIST = "plots:market";

    private static final String ACTION_GO = "plots:market-go";
    private static final String ACTION_TAKE = "plots:market-take";
    private static final String CONDITION_EMPTY = "plots:market-empty";

    /** One row: a plot for sale or a plot to rent. */
    sealed interface Offer permits Sale, Rent {
        PlotId plot();
    }

    record Sale(ForSale sale) implements Offer {
        @Override
        public PlotId plot() {
            return sale.plot();
        }
    }

    record Rent(ForRent rent) implements Offer {
        @Override
        public PlotId plot() {
            return rent.plot();
        }
    }

    private final Windows windows;
    private final PlotSales sales;
    private final PlotRents rents;
    private final PlotTravel travel;
    private final Scheduler scheduler;
    private final Messages messages;

    public MarketMenu(
            MenuBindings bindings,
            Windows windows,
            PlotSales sales,
            PlotRents rents,
            PlotTravel travel,
            Function<PlotId, String> titles,
            Function<UUID, String> names,
            Messages messages,
            Scheduler scheduler) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.sales = Objects.requireNonNull(sales, "sales");
        this.rents = Objects.requireNonNull(rents, "rents");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(bindings, "bindings");
        Objects.requireNonNull(titles, "titles");
        Objects.requireNonNull(names, "names");
        this.messages = Objects.requireNonNull(messages, "messages");

        bindings.list(LIST, context -> offers());
        bindings.action(ACTION_GO, this::go);
        bindings.action(ACTION_TAKE, this::take);
        bindings.condition(CONDITION_EMPTY, (context, arguments) -> offers().isEmpty());
        bindings.placeholder(
                "market_kind", context -> offerOf(context).map(MarketMenu::kind).orElse(""));
        // A sale and a rent are told apart at a glance: the emerald a sale is paid in, the clock a rent runs on.
        bindings.placeholder(
                "market_icon",
                context -> offerOf(context)
                        .map(offer -> offer instanceof Sale ? "EMERALD" : "CLOCK")
                        .orElse("EMERALD"));
        bindings.placeholder(
                "market_plot",
                context -> offerOf(context)
                        .map(offer -> titles.apply(offer.plot()))
                        .orElse(""));
        bindings.placeholder(
                "market_owner",
                context -> offerOf(context)
                        .map(offer -> names.apply(
                                offer instanceof Sale sale
                                        ? sale.sale().seller()
                                        : ((Rent) offer).rent().owner()))
                        .orElse(""));
        bindings.placeholder(
                "market_price",
                context -> offerOf(context)
                        .map(offer -> ReadableMoney.of(
                                offer instanceof Sale sale
                                        ? sale.sale().price()
                                        : ((Rent) offer).rent().price(),
                                messages,
                                context.viewer()))
                        .orElse(""));
        // Blank on a sale, which leaves the row out of the tile: a sale is for good.
        bindings.placeholder(
                "market_period",
                context -> offerOf(context)
                        .filter(Rent.class::isInstance)
                        .map(offer -> ReadableLengths.of(((Rent) offer).rent().period(), messages, context.viewer()))
                        .orElse(""));
        bindings.placeholder("market_count", context -> String.valueOf(offers().size()));
    }

    /** Show what is on the market. */
    public void open(Player player) {
        Objects.requireNonNull(player, "player");
        windows.open(player, MENU, null);
    }

    /** Everything on offer: what is for sale first, then what is to rent. */
    private List<Offer> offers() {
        List<Offer> all = new ArrayList<>();
        sales.onTheMarket().forEach(sale -> all.add(new Sale(sale)));
        rents.onOffer().forEach(rent -> all.add(new Rent(rent)));
        return all;
    }

    /** Go to the plot on the clicked row, to look before buying. */
    private void go(MenuActionContext context) {
        Player viewer = context.viewer();
        Offer offer = context.entry(Offer.class);
        viewer.closeInventory();
        travel.goToPlot(viewer, offer.plot());
    }

    /**
     * Buy or rent the plot on the clicked row, after the file's confirm.
     *
     * <p>The permission is the command's: somebody who may not type {@code /plot buy} may not click it either.
     */
    private void take(MenuActionContext context) {
        Player viewer = context.viewer();
        Offer offer = context.entry(Offer.class);
        viewer.closeInventory();
        String node = offer instanceof Sale ? "uxmplots.sell" : "uxmplots.rent";
        if (!viewer.hasPermission(node)) {
            messages.send(viewer, Keys.COMMAND_NO_PERMISSION);
            return;
        }
        scheduler.async(() -> {
            if (offer instanceof Sale) {
                sales.buy(viewer, offer.plot());
            } else {
                rents.take(viewer, offer.plot());
            }
        });
    }

    private static String kind(Offer offer) {
        return offer instanceof Sale ? "sale" : "rent";
    }

    private static Optional<Offer> offerOf(MenuContext context) {
        return context.entry().filter(Offer.class::isInstance).map(Offer.class::cast);
    }
}
