package com.uxplima.plots.adapter.outbound.currency;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;

/**
 * Any economy at all, described by hand: a balance read through a placeholder, moved by two commands.
 *
 * <p>This is the escape hatch, and it exists so that a server running an economy nobody has heard of is
 * never stuck. The operator writes the placeholder that reads a balance and the two console commands that
 * add and take, and this plugin needs to know nothing about the plugin behind them.
 *
 * <p>It is the one place this plugin runs somebody else's command, and it is the operator's own command
 * rather than a guess. Everything else pays through an interface, because a plugin that paid by running
 * commands cannot tell whether the money arrived.
 *
 * <p>The take is not safe against a race and cannot be. Reading a balance and then running a command is two
 * steps, and nothing between them is this plugin's to lock. So the read is done first and the command is
 * run only if it passes, which closes the honest half: a player who never had the money is refused. A
 * player who spends it in the half second between is the operator's own economy telling them so.
 */
public final class PlaceholderCurrency implements Currency {

    /** What the operator writes where the player's name goes. */
    public static final String PLAYER = "{player}";

    /** What they write where the amount goes. */
    public static final String AMOUNT = "{amount}";

    private final CurrencyId id;
    private final String balancePlaceholder;
    private final String giveCommand;
    private final String takeCommand;
    private final BiFunction<UUID, String, String> resolve;
    private final Consumer<String> console;

    /**
     * @param resolve turns a placeholder and a player into the text the expansion answers
     * @param console runs one line as the server itself
     */
    public PlaceholderCurrency(
            CurrencyId id,
            String balancePlaceholder,
            String giveCommand,
            String takeCommand,
            BiFunction<UUID, String, String> resolve,
            Consumer<String> console) {
        this.id = Objects.requireNonNull(id, "id");
        this.balancePlaceholder = Objects.requireNonNull(balancePlaceholder, "balancePlaceholder");
        this.giveCommand = Objects.requireNonNull(giveCommand, "giveCommand");
        this.takeCommand = Objects.requireNonNull(takeCommand, "takeCommand");
        this.resolve = Objects.requireNonNull(resolve, "resolve");
        this.console = Objects.requireNonNull(console, "console");
    }

    @Override
    public CurrencyId id() {
        return id;
    }

    /** Ready when the operator described all three parts of it. A half written one is not usable. */
    @Override
    public boolean isReady() {
        return !balancePlaceholder.isBlank() && !giveCommand.isBlank() && !takeCommand.isBlank();
    }

    /**
     * Whatever the operator's commands can do.
     *
     * <p>Assumed to reach an absent player, because a console command usually does and the alternative is
     * refusing to pay somebody who is asleep on an economy that would have handled it. An operator whose
     * commands need the player online says so by not using this type.
     */
    @Override
    public boolean paysOffline() {
        return true;
    }

    @Override
    public boolean isWhole() {
        return false;
    }

    @Override
    public Money balanceOf(UUID player) {
        Objects.requireNonNull(player, "player");
        if (!isReady()) {
            return Money.zero(id);
        }
        String answered = resolve.apply(player, balancePlaceholder).trim();
        try {
            // A balance written with thousands separators is the usual shape an expansion answers in, and
            // dropping them beats refusing a server their own number.
            return new Money(id, new BigDecimal(answered.replace(",", "")));
        } catch (NumberFormatException notANumber) {
            return Money.zero(id);
        }
    }

    @Override
    public boolean take(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        if (!isReady() || balanceOf(player).compareTo(amount) < 0) {
            return false;
        }
        console.accept(filled(takeCommand, player, amount));
        return true;
    }

    @Override
    public boolean give(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        if (!isReady()) {
            return false;
        }
        console.accept(filled(giveCommand, player, amount));
        return true;
    }

    /**
     * The operator's line with the two holes filled.
     *
     * <p>The id goes in rather than the name. Every economy plugin worth bridging takes one, a name is a
     * thing a player changes, and a name with a space in it would break the line apart.
     */
    private static String filled(String command, UUID player, Money amount) {
        return command.replace(PLAYER, player.toString())
                .replace(AMOUNT, amount.amount().toPlainString());
    }
}
