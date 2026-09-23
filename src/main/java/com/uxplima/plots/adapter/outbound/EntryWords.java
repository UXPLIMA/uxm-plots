package com.uxplima.plots.adapter.outbound;

import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.uxmlib.text.message.MessageKey;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * What a catalogue entry is called, in the reader's words.
 *
 * <p>Every catalogue tells an operator that a word may be written as it stands or as {@code @some.key}, taken from
 * the message catalogue so each player reads it in their own language. Nothing read the mark: a disc written as
 * {@code @feel.music.cat} reached every player as those characters. A word that starts with the mark and holds no
 * space is a key; anything else is the operator's own word and stands as written.
 */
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
        // A key nobody wrote reads as its path, which is what a catalogue draws for a missing line and is how an
        // operator finds the line they forgot.
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, MessageKey.of(path, path)));
    }
}
