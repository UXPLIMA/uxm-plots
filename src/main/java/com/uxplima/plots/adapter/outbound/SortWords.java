package com.uxplima.plots.adapter.outbound;

import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.archive.HallSort;
import com.uxplima.plots.domain.gallery.GallerySort;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * The order a list is read in, in the reader's words.
 *
 * <p>The sort button of the gallery and of the hall wrote the order as its id, so a Turkish player read "Okunuş:
 * newest" under a Turkish title. The id stays a placeholder of its own: an operator's condition compares it, and a
 * word in the reader's language is no thing to compare.
 */
public final class SortWords {

    private SortWords() {}

    public static String of(GallerySort sort, Messages messages, Audience reader) {
        Objects.requireNonNull(sort, "sort");
        Keys word =
                switch (sort) {
                    case TRENDING -> Keys.SORT_WORD_TRENDING;
                    case RATING -> Keys.SORT_WORD_RATING;
                    case VISITS -> Keys.SORT_WORD_VISITS;
                    case NEWEST -> Keys.SORT_WORD_NEWEST;
                    case OLDEST -> Keys.SORT_WORD_OLDEST;
                    case TIPS -> Keys.SORT_WORD_TIPS;
                };
        return said(word, messages, reader);
    }

    public static String of(HallSort sort, Messages messages, Audience reader) {
        Objects.requireNonNull(sort, "sort");
        Keys word =
                switch (sort) {
                    case NEWEST -> Keys.SORT_WORD_NEWEST;
                    case OLDEST -> Keys.SORT_WORD_OLDEST;
                    case PLACE -> Keys.SORT_WORD_PLACE;
                    case SCORE -> Keys.SORT_WORD_SCORE;
                };
        return said(word, messages, reader);
    }

    private static String said(Keys word, Messages messages, Audience reader) {
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, word));
    }
}
