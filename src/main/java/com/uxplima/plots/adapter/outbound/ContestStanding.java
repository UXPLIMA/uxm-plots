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

public final class ContestStanding {

    private ContestStanding() {}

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
