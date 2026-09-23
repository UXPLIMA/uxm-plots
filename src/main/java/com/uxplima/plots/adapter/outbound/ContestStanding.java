package com.uxplima.plots.adapter.outbound;

import java.time.Instant;
import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * Where a contest stands, in the reader's words: its phase and what is left of it, or its phase alone once it is over.
 *
 * <p>The list, the info page and the window each wrote the phase and the time left as one line, so a contest that had
 * closed for good read "closed, 0s left" in all three. A closed contest has no time left to count.
 *
 * <p>{@link #of} hands it back as MiniMessage, so a chat line keeps the colours its language file gave it. A window
 * inserts a placeholder as the words it is given and would show those colours as their codes, so it takes
 * {@link #words} and colours the line itself.
 */
public final class ContestStanding {

    private ContestStanding() {}

    /** The same, as words alone, for a window line that gives them its own colour. */
    public static String words(ContestSpec contest, Instant now, Messages messages, Audience reader) {
        return PlainTextComponentSerializer.plainText()
                .serialize(MiniMessage.miniMessage().deserialize(of(contest, now, messages, reader)));
    }

    public static String of(ContestSpec contest, Instant now, Messages messages, Audience reader) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        ContestPhase phase = contest.phaseAt(now);
        String word = PhaseWords.of(phase, messages, reader);
        if (phase == ContestPhase.CLOSED) {
            return MiniMessage.miniMessage()
                    .serialize(messages.render(reader, Keys.CONTEST_STANDING_OVER, Text.placeholder("phase", word)));
        }
        return MiniMessage.miniMessage()
                .serialize(messages.render(
                        reader,
                        Keys.CONTEST_STANDING_RUNNING,
                        Text.placeholder("phase", word),
                        Text.placeholder(
                                "left", ReadableLengths.of(contest.schedule().phaseLeftAt(now), messages, reader))));
    }
}
