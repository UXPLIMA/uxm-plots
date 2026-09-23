package com.uxplima.plots.adapter.outbound;

import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * Which of the five things about a plot's feel a line is about, in the reader's words.
 *
 * <p>The reply to {@code /plot feel weather storm} said "this plot's weather is storm" in every language, the kind
 * and the choice both as the ids a command takes.
 */
public final class KindWords {

    private KindWords() {}

    public static String of(Kind kind, Messages messages, Audience reader) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        Keys word =
                switch (kind) {
                    case MUSIC -> Keys.FEEL_KIND_MUSIC;
                    case AMBIENCE -> Keys.FEEL_KIND_AMBIENCE;
                    case TIME -> Keys.FEEL_KIND_TIME;
                    case WEATHER -> Keys.FEEL_KIND_WEATHER;
                    case HOLOGRAM -> Keys.FEEL_KIND_HOLOGRAM;
                };
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, word));
    }
}
