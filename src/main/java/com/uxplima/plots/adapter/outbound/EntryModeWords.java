package com.uxplima.plots.adapter.outbound;

import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * What an entrant enters a contest with, in the reader's words.
 *
 * <p>The info page and the contest editor wrote it as its id, {@code own-plot}, which is a word of the contest
 * file and not of any language.
 */
public final class EntryModeWords {

    private EntryModeWords() {}

    public static String of(EntryMode mode, Messages messages, Audience reader) {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        Keys word =
                switch (mode) {
                    case OWN_PLOT -> Keys.CONTEST_MODE_OWN_PLOT;
                    case FRESH_PLOT -> Keys.CONTEST_MODE_FRESH_PLOT;
                };
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, word));
    }
}
