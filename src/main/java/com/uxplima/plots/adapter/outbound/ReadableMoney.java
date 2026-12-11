package com.uxplima.plots.adapter.outbound;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.text.message.MessageKey;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * An amount of money in the reader's words: the number, then the currency's name in their language.
 *
 * <p>A currency is the operator's, named by an id in {@code currencies.conf}, so its name cannot be a key this
 * plugin ships. It is a line under {@code currency} in each language file instead, keyed by the id, and a
 * currency a file does not name reads as its id. A Turkish reader was told a plot cost "100.00 diamonds".
 */
public final class ReadableMoney {

    /** Where a language file names a currency, followed by the currency's id. */
    public static final String SECTION = "currency.";

    private ReadableMoney() {}

    public static String of(Money money, Messages messages, Audience reader) {
        Objects.requireNonNull(money, "money");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        return number(money.amount()) + " " + name(money.currency(), messages, reader);
    }

    /**
     * An amount as a reader writes it: a whole amount with no decimals, any other with both places. Twelve
     * diamonds read "12.00 diamonds", and nobody owns a hundredth of a diamond.
     */
    public static String number(BigDecimal amount) {
        Objects.requireNonNull(amount, "amount");
        BigDecimal stripped = amount.stripTrailingZeros();
        return stripped.scale() <= 0
                ? stripped.setScale(0, RoundingMode.UNNECESSARY).toPlainString()
                : amount.setScale(Math.max(amount.scale(), Money.PLACES), RoundingMode.UNNECESSARY)
                        .toPlainString();
    }

    /**
     * An amount with its currency's id, for a line drawn with no reader to name the currency for: a sign, a
     * hologram, a shop tile. Whole amounts read whole there too; a plot tipped 25 diamonds read
     * "25.00 diamonds" on its hologram.
     */
    public static String plain(Money money) {
        Objects.requireNonNull(money, "money");
        return number(money.amount()) + " " + money.currency().id();
    }

    /**
     * A currency alone, in the reader's words: what a refusal names when it says a currency cannot be used.
     * It named the id, so a Turkish reader was told this server cannot take "diamonds".
     */
    public static String name(CurrencyId currency, Messages messages, Audience reader) {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        String id = currency.id();
        return PlainTextComponentSerializer.plainText()
                .serialize(messages.render(reader, MessageKey.of(SECTION + id, id)));
    }
}
