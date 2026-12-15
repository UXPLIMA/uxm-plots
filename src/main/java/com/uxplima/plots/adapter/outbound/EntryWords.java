package com.uxplima.plots.adapter.outbound;

import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.uxmlib.text.message.MessageKey;
import com.uxplima.uxmlib.text.message.Messages;

public final class EntryWords {

    private static final char KEY_MARK = '@';

    private EntryWords() {}

    public static String of(String word, Messages messages, Audience reader) {
        Objects.requireNonNull(word, "word");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        String written = word.strip();
        if (written.length() < 2 || written.charAt(0) != KEY_MARK) {
            return word;
        }
        String path = written.substring(1);
        if (path.chars().anyMatch(Character::isWhitespace)) {
            return word;
        }
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, MessageKey.of(path, path)));
    }
}
