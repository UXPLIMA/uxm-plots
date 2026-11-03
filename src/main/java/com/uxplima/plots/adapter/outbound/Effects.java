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

/**
 * Runs a list of effects an operator wrote, for one player.
 *
 * <p>The family rule is that every interaction a player can have fires any number of messages, titles,
 * action bars, boss bars, sounds, particles and commands, in the order the operator wrote them, and never
 * one line this plugin decided. This is the one place that runs such a list, so every interaction that
 * grows one runs it the same way and an operator learns one grammar.
 *
 * <p>A list that is empty is not a mistake. It means the operator wants what this plugin says by default,
 * which is one line out of the message catalogue and therefore one line in the player's own language. A
 * line written here is written once, in one language, and that is the trade an operator makes when they
 * take the wording over.
 *
 * <p>A line that cannot be read costs that one interaction its effect and puts the reason in the console.
 * The alternative is a mistyped sound name taking down the thing the effect was decorating, which is always
 * the worse failure: a player would rather be refused quietly than not refused at all.
 */
public final class Effects {

    private final java.util.function.BiFunction<net.kyori.adventure.audience.Audience, String, String> style;
    private final Logger logger;
    private final Server server;
    private final Scheduler scheduler;

    /** The monies, as a supplier: the runner is built before they are and reads them when a line asks. */
    private final Supplier<Currencies> monies;

    /**
     * The catalogue a line's {@code @key} is read from, as a supplier: the runner is built before it is.
     *
     * <p>Empty answers the key's own path, which is what a catalogue draws for a key nobody wrote.
     */
    private final Supplier<java.util.Optional<com.uxplima.uxmlib.text.message.Messages>> catalogue;

    /** A runner with no catalogue behind it, whose {@code @key} lines draw the key's path. */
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

    /**
     * The same, with the theme's pass over the words of each line.
     *
     * @param style what the words of a text part become for one reader: the theme's roles and labels turned into
     *     colours, the way every line of the language files is. Without it a line an operator wrote in those
     *     roles, and the one this plugin ships for a vote, reached the player as its raw markup. The engine hands
     *     it the words alone, never the {@code [message]} in front of them, a sound name or a command.
     */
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

    /**
     * Run every line for this player, in the order they were written.
     *
     * @return whether anything ran, so a caller can fall back to its own line when nothing did
     */
    public boolean run(Player player, List<String> lines) {
        return runWith(player, lines, Map.of());
    }

    /** Run every line with the words a keyed line may name, which a written line has already had put in. */
    private boolean runWith(Player player, List<String> lines, Map<String, String> words) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(lines, "lines");
        if (lines.isEmpty()) {
            return false;
        }
        ActionList parsed;
        try {
            // Read here, on whatever thread asked. Reading touches nothing, so a line that cannot be read
            // is still answered false to the caller rather than discovered a tick later on another thread.
            parsed = ActionList.parse(lines);
        } catch (RuntimeException unreadable) {
            logger.warn("An effect list could not be run for {}", player.getName(), unreadable);
            return false;
        }
        if (server.isOwnedByCurrentRegion(player)) {
            return runParsed(player, parsed, words);
        }
        // Run where the player is. A list is asked for from the async lane as often as not: a contest
        // vote is judged there, and a report is decided there. The lines themselves are not all safe off
        // the player's thread: a [give-money] paid in an item currency puts items into an inventory, and
        // an inventory belongs to the region that owns its player. The config tells an operator to write
        // exactly that line to pay a reporter.
        scheduler.entity(player, () -> runParsed(player, parsed, words));
        return true;
    }

    /** Run a list that has been read, on the player's own thread. */
    private boolean runParsed(Player player, ActionList parsed, Map<String, String> words) {
        try {
            parsed.run(context(player, words));
            return true;
        } catch (ActionCostException refused) {
            // A price nobody can pay is the operator's gate doing its job, not a fault. It is said once
            // at debug and never with a stack trace: a busy server would otherwise fill its log with a
            // rule working, and an operator reading warnings would go looking for a defect.
            //
            // And it answers true. The list ran and stopped where the cost said it should, so everything
            // before the cost has already been said. False means nothing ran, which invites the caller to
            // put this plugin's own line on top of words the player has just read.
            logger.debug("event=effect_cost_refused player={} reason={}", player.getName(), refused.getMessage());
            return true;
        } catch (RuntimeException unreadable) {
            logger.warn("An effect list could not be run for {}", player.getName(), unreadable);
            return false;
        }
    }

    /**
     * The same, with words the operator may drop into any line.
     *
     * <p>A notice that cannot name the builder it is about is a notice nobody can write. The words are
     * written the way a MiniMessage tag is written, {@code <builder>}, because that is the grammar an
     * operator is already in the middle of using on the same line, and an unknown tag is what MiniMessage
     * would have left alone anyway.
     *
     * <p>Substituted before the list is parsed rather than after, so a word lands inside a title, a sound
     * argument or a command exactly as it lands inside a message.
     */
    public boolean run(Player player, List<String> lines, Map<String, String> words) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(lines, "lines");
        Objects.requireNonNull(words, "words");
        if (words.isEmpty()) {
            return run(player, lines);
        }
        List<String> filled = lines.stream().map(line -> fill(line, words)).toList();
        // A written line has its words now. A line that names a key reads its words when the key is read, so they
        // go along: the lines this plugin ships are keys, so each reads in the player's language, and they name the
        // builder and the contest like any other.
        return runWith(player, filled, words);
    }

    private static String fill(String line, Map<String, String> words) {
        String filled = line;
        for (Map.Entry<String, String> word : words.entrySet()) {
            filled = filled.replace("<" + word.getKey() + ">", word.getValue());
        }
        return filled;
    }

    /**
     * Every seam the engine offers, wired to this server.
     *
     * <p>A seam left unwired is the failure this estate keeps paying for, and it has two faces. The older
     * library discards the line: the file is right, the log is clean, and the command never runs. The newer
     * one throws and names the seam, which is better and still costs every line written after it. Neither
     * is a thing an operator can diagnose from a file that reads correctly.
     *
     * <p>So all of them are wired here rather than the three an effect list happened to need the day this
     * class was written. An operator who writes {@code [console]} in a contest's fanfare is writing a verb
     * the grammar documents, and the grammar is the library's rather than ours.
     */
    private ActionContext context(Player player, Map<String, String> words) {
        return ActionContext.builder(Operands.standard())
                .player(player)
                .target(player)
                .itemStore(ItemStore.inventory())
                // The whole server. A list run for each player in turn would say a broadcast once per
                // player, so a line that broadcasts belongs to a list somebody runs once.
                .broadcast(server)
                // A console command goes to the global region: on Folia the thread that owns this player may not
                // dispatch one, and the line threw and did nothing.
                .consoleSink(line -> scheduler.global(() -> server.dispatchCommand(server.getConsoleSender(), line)))
                .playerSink(line -> server.dispatchCommand(player, line))
                .later(takesTheBarDown(player))
                .wallet(wallet())
                // A text part may name its words by key, [title] @plot.welcome, and they are read in this
                // player's own language. Each part names its own, so a subtitle and a bar can each have one.
                .words(path -> wordsFor(player, path, words))
                // Painted after the line is read, so the pass sees words and nothing the engine reads. Before it,
                // the pass ran over the whole line and had to leave the label out of small capitals, because
                // small capitals turned [message] into an action the engine did not know.
                .style(text -> style.apply(player, text))
                // A broadcast reaches players other than this one, and each reads it in their own language.
                .perReader((reader, path) -> wordsFor(reader, path, words), style)
                // 0.174.0 hands a bar to whoever built the context, so a wait that ends early can take it down.
                // Nothing here takes one down yet, so a bar runs its seconds, as it did before.
                .barShown((shownTo, shownBar) -> {})
                .build();
    }

    /** A key's words for one reader, as MiniMessage, or its path when there is no catalogue yet. */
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

    /**
     * The monies an operator named, as the engine asks about them.
     *
     * <p>The engine's currency is an opaque string and ours is a name out of {@code currencies.conf}, so
     * the bridge is that name. A blank one is the operator's preferred money, which is what the engine
     * means by the provider's own default and what somebody writing {@code [take-money] 50} meant.
     *
     * <p>A currency nobody declared reads zero and refuses, which is the engine's own contract for an
     * unknown one. It is not silence: the refusal is what the line was asking about.
     */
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

    /** Either half of a movement, so the two roads through {@code moves} read as the one thing they are. */
    @FunctionalInterface
    private interface Movement {
        boolean of(Currency pool, java.util.UUID who, Money amount);
    }

    /** One movement of money, all or nothing, which is what both halves of the wallet promise. */
    private boolean moves(
            @org.jspecify.annotations.Nullable Player who, String currency, double amount, Movement move) {
        if (amount <= 0.0d) {
            // Nothing to move. The engine's contract says that succeeds, and it says so because a list
            // that asked for nothing has not failed.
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

    /** The pool a line named, or the operator's preferred one when it named none. */
    private java.util.Optional<Currency> money(String currency) {
        Currencies declared = monies.get();
        return currency.isBlank() ? declared.preferred() : declared.find(new CurrencyId(currency));
    }

    /**
     * How the one verb that happens twice asks for its second half.
     *
     * <p>{@code [bossbar]} puts a bar up and needs something to take it down again. The engine knows no
     * scheduler on purpose, so it asks whoever built the context, and unasked it throws: the bar is already
     * on the player by then, so it stays there until they log out and every line after it is lost.
     *
     * <p>The entity lane and not the global one. A bar belongs to one player and under Folia the region
     * ticking them is the one allowed to touch them. It also answers correctly for a player who left: the
     * entity is gone, so the task is dropped rather than run against nobody.
     */
    private BiConsumer<Duration, Runnable> takesTheBarDown(Player subject) {
        return (delay, what) -> scheduler.entityLater(subject, delay, what);
    }
}
