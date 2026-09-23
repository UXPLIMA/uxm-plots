package com.uxplima.plots.adapter.outbound;

import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * Where a contest has got to, in the reader's words.
 *
 * <p>The contest bar, the contest window, the info page, the bench and three refusals all wrote the phase as its
 * id, so a Turkish entrant watched a bar that said "building" over a countdown in Turkish. An announcement keeps
 * the id: that one is a token in an operator's own line.
 */
public final class PhaseWords {

    private PhaseWords() {}

    public static String of(ContestPhase phase, Messages messages, Audience reader) {
        Objects.requireNonNull(phase, "phase");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        Keys word =
                switch (phase) {
                    case ANNOUNCED -> Keys.CONTEST_PHASE_ANNOUNCED;
                    case BUILDING -> Keys.CONTEST_PHASE_BUILDING;
                    case LOCKED -> Keys.CONTEST_PHASE_LOCKED;
                    case JUDGING -> Keys.CONTEST_PHASE_JUDGING;
                    case CLOSED -> Keys.CONTEST_PHASE_CLOSED;
                };
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, word));
    }
}
