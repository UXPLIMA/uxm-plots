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

@NullMarked
public final class TipsMenu {

    public static final String MENU = "tips";

    public static final int ROWS = 4;

    public static final String LIST = "plots:tips";

    private static final String CONDITION_EMPTY = "plots:tips-empty";

    private final TipRepository tips;
    private final Messages messages;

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

    public void forget(UUID player) {
        lastCount.remove(player);
    }

    private static Optional<Money> moneyOf(MenuContext context) {
        return context.entry().filter(Money.class::isInstance).map(Money.class::cast);
    }
}
