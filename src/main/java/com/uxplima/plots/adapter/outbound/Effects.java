package com.uxplima.plots.adapter.outbound;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.condition.ItemStore;
import com.uxplima.uxmlib.condition.Wallet;
import com.uxplima.uxmlib.condition.action.ActionContext;
import com.uxplima.uxmlib.condition.action.ActionCostException;
import com.uxplima.uxmlib.condition.action.ActionList;
import com.uxplima.uxmlib.content.Operands;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.slf4j.Logger;

public final class Effects {

    private final java.util.function.BiFunction<net.kyori.adventure.audience.Audience, String, String> style;
    private final Logger logger;
    private final Server server;
    private final Scheduler scheduler;

    private final Supplier<Currencies> monies;

    private final Supplier<java.util.Optional<com.uxplima.uxmlib.text.message.Messages>> catalogue;

    public Effects(Logger logger, Server server, Scheduler scheduler, Supplier<Currencies> monies) {
        this(logger, server, scheduler, monies, java.util.Optional::empty);
    }

    public Effects(
            Logger logger,
            Server server,
            Scheduler scheduler,
            Supplier<Currencies> monies,
            Supplier<java.util.Optional<com.uxplima.uxmlib.text.message.Messages>> catalogue) {
        this(logger, server, scheduler, monies, catalogue, (reader, line) -> line);
    }

    public Effects(
            Logger logger,
            Server server,
            Scheduler scheduler,
            Supplier<Currencies> monies,
            Supplier<java.util.Optional<com.uxplima.uxmlib.text.message.Messages>> catalogue,
            java.util.function.BiFunction<net.kyori.adventure.audience.Audience, String, String> style) {
        this.style = Objects.requireNonNull(style, "style");
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.monies = Objects.requireNonNull(monies, "monies");
    }

    public boolean run(Player player, List<String> lines) {
        return runWith(player, lines, Map.of());
    }

    private boolean runWith(Player player, List<String> lines, Map<String, String> words) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(lines, "lines");
        if (lines.isEmpty()) {
            return false;
        }
        ActionList parsed;
        try {
            parsed = ActionList.parse(lines);
        } catch (RuntimeException unreadable) {
            logger.warn("An effect list could not be run for {}", player.getName(), unreadable);
            return false;
        }
        if (server.isOwnedByCurrentRegion(player)) {
            return runParsed(player, parsed, words);
        }
        scheduler.entity(player, () -> runParsed(player, parsed, words));
        return true;
    }

    private boolean runParsed(Player player, ActionList parsed, Map<String, String> words) {
        try {
            parsed.run(context(player, words));
            return true;
        } catch (ActionCostException refused) {
            logger.debug("event=effect_cost_refused player={} reason={}", player.getName(), refused.getMessage());
            return true;
        } catch (RuntimeException unreadable) {
            logger.warn("An effect list could not be run for {}", player.getName(), unreadable);
            return false;
        }
    }

    public boolean run(Player player, List<String> lines, Map<String, String> words) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(lines, "lines");
        Objects.requireNonNull(words, "words");
        if (words.isEmpty()) {
            return run(player, lines);
        }
        List<String> filled = lines.stream().map(line -> fill(line, words)).toList();
        return runWith(player, filled, words);
    }

    private static String fill(String line, Map<String, String> words) {
        String filled = line;
        for (Map.Entry<String, String> word : words.entrySet()) {
            filled = filled.replace("<" + word.getKey() + ">", word.getValue());
        }
        return filled;
    }

    private ActionContext context(Player player, Map<String, String> words) {
        return ActionContext.builder(Operands.standard())
                .player(player)
                .target(player)
                .itemStore(ItemStore.inventory())
                .broadcast(server)
                .consoleSink(line -> scheduler.global(() -> server.dispatchCommand(server.getConsoleSender(), line)))
                .playerSink(line -> server.dispatchCommand(player, line))
                .later(takesTheBarDown(player))
                .wallet(wallet())
                .words(path -> wordsFor(player, path, words))
                .style(text -> style.apply(player, text))
                .perReader((reader, path) -> wordsFor(reader, path, words), style)
                .barShown((shownTo, shownBar) -> {})
                .build();
    }

    private @org.jspecify.annotations.Nullable String wordsFor(
            net.kyori.adventure.audience.Audience reader, String path, Map<String, String> words) {
        net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[] filled = words.entrySet().stream()
                .map(word -> com.uxplima.uxmlib.text.Text.placeholder(word.getKey(), word.getValue()))
                .toArray(net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[]::new);
        return catalogue
                .get()
                .map(messages -> net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()
                        .serialize(messages.render(
                                reader, com.uxplima.uxmlib.text.message.MessageKey.of(path, path), filled)))
                .orElse(path);
    }

    private Wallet wallet() {
        return new Wallet() {

            @Override
            public double balance(@org.jspecify.annotations.Nullable Player who, String currency) {
                return money(currency)
                        .filter(Currency::isReady)
                        .filter(unused -> who != null)
                        .map(pool -> pool.balanceOf(
                                        Objects.requireNonNull(who, "who").getUniqueId())
                                .amount()
                                .doubleValue())
                        .orElse(0.0d);
            }

            @Override
            public boolean withdraw(@org.jspecify.annotations.Nullable Player who, String currency, double amount) {
                return moves(who, currency, amount, Currency::take);
            }

            @Override
            public boolean deposit(@org.jspecify.annotations.Nullable Player who, String currency, double amount) {
                return moves(who, currency, amount, Currency::give);
            }
        };
    }

    @FunctionalInterface
    private interface Movement {
        boolean of(Currency pool, java.util.UUID who, Money amount);
    }

    private boolean moves(
            @org.jspecify.annotations.Nullable Player who, String currency, double amount, Movement move) {
        if (amount <= 0.0d) {
            return true;
        }
        if (who == null) {
            return false;
        }
        return money(currency)
                .filter(Currency::isReady)
                .map(pool ->
                        move.of(pool, who.getUniqueId(), new Money(pool.id(), java.math.BigDecimal.valueOf(amount))))
                .orElse(false);
    }

    private java.util.Optional<Currency> money(String currency) {
        Currencies declared = monies.get();
        return currency.isBlank() ? declared.preferred() : declared.find(new CurrencyId(currency));
    }

    private BiConsumer<Duration, Runnable> takesTheBarDown(Player subject) {
        return (delay, what) -> scheduler.entityLater(subject, delay, what);
    }
}
