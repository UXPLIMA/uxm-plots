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

public final class ReadableMoney {

    public static final String SECTION = "currency.";

    private ReadableMoney() {}

    public static String of(Money money, Messages messages, Audience reader) {
        Objects.requireNonNull(money, "money");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        return number(money.amount()) + " " + name(money.currency(), messages, reader);
    }

    public static String number(BigDecimal amount) {
        Objects.requireNonNull(amount, "amount");
        BigDecimal stripped = amount.stripTrailingZeros();
        return stripped.scale() <= 0
                ? stripped.setScale(0, RoundingMode.UNNECESSARY).toPlainString()
                : amount.setScale(Math.max(amount.scale(), Money.PLACES), RoundingMode.UNNECESSARY)
                        .toPlainString();
    }

    public static String plain(Money money) {
        Objects.requireNonNull(money, "money");
        return number(money.amount()) + " " + money.currency().id();
    }

    public static String name(CurrencyId currency, Messages messages, Audience reader) {
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        String id = currency.id();
        return PlainTextComponentSerializer.plainText()
                .serialize(messages.render(reader, MessageKey.of(SECTION + id, id)));
    }
}
