package com.uxplima.plots.adapter.inbound.gui;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.application.port.TipRepository;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * What a plot has been tipped, which is {@code menus/tips.conf}.
 *
 * <p>One tile per currency, because there is no rate between two of them and adding a diamond to a coin would
 * be a number that means nothing. The window is opened over a plot, so every token of the panel answers on it
 * and a visitor can tip from the same screen they read the totals on.
 *
 * <p>The totals are held in memory by the store, so reading them here costs no trip to the database.
 */
@NullMarked
public final class TipsMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "tips";

    /** The rows the window falls back to when its file names none. */
    public static final int ROWS = 4;

    /** The list a file lays the totals out in. */
    public static final String LIST = "plots:tips";

    private static final String CONDITION_EMPTY = "plots:tips-empty";

    private final TipRepository tips;
    private final Messages messages;

    /** How many totals each viewer's list last held, which the empty tile reads. */
    private final Map<UUID, Integer> lastCount = new ConcurrentHashMap<>();

    public TipsMenu(MenuBindings bindings, TipRepository tips, Messages messages) {
        this.tips = Objects.requireNonNull(tips, "tips");
        this.messages = Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(bindings, "bindings");

        bindings.list(LIST, this::read);
        bindings.condition(
                CONDITION_EMPTY,
                (context, arguments) -> lastCount.getOrDefault(context.viewer().getUniqueId(), 0) == 0);
        bindings.placeholder(
                "tip_amount",
                context -> moneyOf(context)
                        .map(money -> ReadableMoney.of(money, this.messages, context.viewer()))
                        .orElse(""));
        bindings.placeholder(
                "tip_currency",
                context -> moneyOf(context)
                        .map(money -> ReadableMoney.name(money.currency(), this.messages, context.viewer()))
                        .orElse(""));
    }

    private List<Money> read(MenuContext context) {
        List<Money> totals = MenuVerbs.plotOf(context).map(tips::of).orElse(List.of());
        lastCount.put(context.viewer().getUniqueId(), totals.size());
        return totals;
    }

    /** Forget a player who has left, so the map holds only the people online. */
    public void forget(UUID player) {
        lastCount.remove(player);
    }

    private static Optional<Money> moneyOf(MenuContext context) {
        return context.entry().filter(Money.class::isInstance).map(Money.class::cast);
    }
}
