package com.uxplima.plots.adapter.outbound;

import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.uxmlib.text.message.MessageKey;
import com.uxplima.uxmlib.text.message.Messages;

public final class CategoryWords {

    public static final String SECTION = "category.";

    private CategoryWords() {}

    public static String of(String category, Messages messages, Audience reader) {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        MessageKey key = ContestVote.OVERALL.equals(category)
                ? Keys.CATEGORY_OVERALL
                : MessageKey.of(SECTION + category, category);
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, key));
    }
}
