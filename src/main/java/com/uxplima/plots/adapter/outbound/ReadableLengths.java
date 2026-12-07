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

    private static final long MINUTE = 60L;
    private static final long HOUR = 60L * MINUTE;
    private static final long DAY = 24L * HOUR;

    private ReadableLengths() {}

    public static String of(Duration length, Messages messages, Audience reader) {
        Objects.requireNonNull(length, "length");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        long[] parts = parts(length);
        Keys[] units = {Keys.TIME_DAYS, Keys.TIME_HOURS, Keys.TIME_MINUTES, Keys.TIME_SECONDS};
        int first = 0;
        while (first < parts.length - 1 && parts[first] == 0) {
            first++;
        }
        String said = unit(messages, reader, units[first], parts[first]);
        if (first + 1 < parts.length && parts[first + 1] > 0) {
            said += " " + unit(messages, reader, units[first + 1], parts[first + 1]);
        }
        return said;
    }

    /**
     * Days, hours, minutes and seconds of {@code length}, rounded up to the smaller of the two units shown.
     *
     * <p>Up, because every length here is time left, and time left is counted the way a clock on a wall counts
     * it: a contest that runs three days reads {@code 3d} when it opens rather than {@code 2d 23h} a second
     * later, and a minute that has not ended is still a minute left. A smaller unit that comes to nothing is
     * left out, so a whole day reads {@code 1d} rather than {@code 1d 0h}.
     */
    static long[] parts(Duration length) {
        long seconds = length.isNegative() ? 0L : length.toSeconds() + (length.toNanosPart() > 0 ? 1L : 0L);
        long step;
        if (seconds > DAY) {
            step = HOUR;
        } else if (seconds > HOUR) {
            step = MINUTE;
        } else {
            step = 1L;
        }
        long rounded = (seconds + step - 1) / step * step;
        return new long[] {rounded / DAY, rounded % DAY / HOUR, rounded % HOUR / MINUTE, rounded % MINUTE};
    }

    private static String unit(Messages messages, Audience reader, Keys key, long count) {
        return PlainTextComponentSerializer.plainText()
                .serialize(messages.render(reader, key, Text.placeholder("n", String.valueOf(count))));
    }
}
