package com.uxplima.plots.adapter.outbound;

import java.time.Duration;
import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;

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
