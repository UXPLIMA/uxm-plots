package com.uxplima.plots.adapter.outbound.currency;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;

public final class PlaceholderCurrency implements Currency {

    public static final String PLAYER = "{player}";

    public static final String AMOUNT = "{amount}";

    private static final java.util.regex.Pattern NOT_A_NUMBER = java.util.regex.Pattern.compile("[^0-9.,-]");

    private final CurrencyId id;
    private final String balancePlaceholder;
    private final String giveCommand;
    private final String takeCommand;
    private final BiFunction<UUID, String, String> resolve;
    private final Consumer<String> console;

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

    @Override
    public boolean isReady() {
        return !balancePlaceholder.isBlank() && !giveCommand.isBlank() && !takeCommand.isBlank();
    }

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
        return new Money(id, amountIn(resolve.apply(player, balancePlaceholder)));
    }

    static BigDecimal amountIn(String answered) {
        String kept = NOT_A_NUMBER.matcher(answered.trim()).replaceAll("");
        if (kept.startsWith("-")) {
            return BigDecimal.ZERO;
        }
        kept = kept.replace("-", "");
        int comma = kept.lastIndexOf(',');
        int dot = kept.lastIndexOf('.');
        if (comma >= 0 && dot >= 0) {
            char decimal = comma > dot ? ',' : '.';
            char grouping = comma > dot ? '.' : ',';
            return parsed(kept.replace(String.valueOf(grouping), "").replace(decimal, '.'));
        }
        char separator = comma >= 0 ? ',' : '.';
        if ((comma < 0 && dot < 0) || kept.indexOf(separator) != kept.lastIndexOf(separator)) {
            return parsed(kept.replace(String.valueOf(separator), ""));
        }
        BigDecimal grouped = parsed(kept.replace(String.valueOf(separator), ""));
        BigDecimal decimal = parsed(kept.replace(separator, '.'));
        return grouped.min(decimal);
    }

    private static BigDecimal parsed(String number) {
        try {
            return number.isEmpty() ? BigDecimal.ZERO : new BigDecimal(number);
        } catch (NumberFormatException notANumber) {
            return BigDecimal.ZERO;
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

    private static String filled(String command, UUID player, Money amount) {
        return command.replace(PLAYER, player.toString())
                .replace(AMOUNT, amount.amount().toPlainString());
    }
}
