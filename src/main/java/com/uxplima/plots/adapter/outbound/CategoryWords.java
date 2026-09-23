package com.uxplima.plots.adapter.outbound;

import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.uxmlib.text.message.MessageKey;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * What a scoring category is called, in the reader's words.
 *
 * <p>A category is an id in a file, {@code build} or {@code detail}, and the id is what the votes are stored under, so
 * it cannot be a sentence in one language. Its words are the line {@code category.<id>} of each language file, and a
 * category nobody wrote a line for reads as its id. The one every card has, {@code overall}, ships with its line: a
 * contest with no categories drew its one row as "overall" in every language.
 */
public final class CategoryWords {

    /** Where a category's words live in a language file. */
    public static final String SECTION = "category.";

    private CategoryWords() {}

    public static String of(String category, Messages messages, Audience reader) {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        // The shipped row by its key, so the line this plugin ships is one the code is seen to send.
        MessageKey key = ContestVote.OVERALL.equals(category)
                ? Keys.CATEGORY_OVERALL
                : MessageKey.of(SECTION + category, category);
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, key));
    }
}
