package com.uxplima.plots.adapter.outbound;

import java.time.Duration;
import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * A length of time in the reader's own units, at most two of them.
 *
 * <p>Two parts because a line is read at a glance: three days and four hours is what somebody wants, and three
 * days, four hours, nine minutes and two seconds is a number they stop to parse. The units are words of the
 * language file, so a Turkish reader reads {@code 3g 4sa} and an operator who prefers {@code 3 days} writes it.
 * It was two copies of {@code 3d 4h} in English, one for a rent and one for the contest bar.
 */
public final class ReadableLengths {

    private ReadableLengths() {}

    public static String of(Duration length, Messages messages, Audience reader) {
        Objects.requireNonNull(length, "length");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        Duration left = length.isNegative() ? Duration.ZERO : length;
        long days = left.toDays();
        long hours = left.toHours() % 24;
        long minutes = left.toMinutes() % 60;
        long seconds = left.toSeconds() % 60;
        if (days > 0) {
            return unit(messages, reader, Keys.TIME_DAYS, days) + " " + unit(messages, reader, Keys.TIME_HOURS, hours);
        }
        if (hours > 0) {
            return unit(messages, reader, Keys.TIME_HOURS, hours) + " "
                    + unit(messages, reader, Keys.TIME_MINUTES, minutes);
        }
        if (minutes > 0) {
            return unit(messages, reader, Keys.TIME_MINUTES, minutes) + " "
                    + unit(messages, reader, Keys.TIME_SECONDS, seconds);
        }
        return unit(messages, reader, Keys.TIME_SECONDS, seconds);
    }

    private static String unit(Messages messages, Audience reader, Keys key, long count) {
        return PlainTextComponentSerializer.plainText()
                .serialize(messages.render(reader, key, Text.placeholder("n", String.valueOf(count))));
    }
}
