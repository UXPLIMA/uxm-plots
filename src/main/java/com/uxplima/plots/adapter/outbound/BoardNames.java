package com.uxplima.plots.adapter.outbound;

import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.board.BoardKind;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * What a board is called, in the reader's words.
 *
 * <p>The board window named its tabs, and the chat heading of {@code /plot leaderboard show} wrote the board's id,
 * {@code rating}, which is the word a command takes and not a name anybody reads.
 */
public final class BoardNames {

    private BoardNames() {}

    public static String of(BoardKind board, Messages messages, Audience reader) {
        Objects.requireNonNull(board, "board");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        Keys name =
                switch (board) {
                    case RATING -> Keys.BOARD_NAME_RATING;
                    case TRENDING -> Keys.BOARD_NAME_TRENDING;
                    case VISITS -> Keys.BOARD_NAME_VISITS;
                    case TIPS -> Keys.BOARD_NAME_TIPS;
                    case LEVEL -> Keys.BOARD_NAME_LEVEL;
                    case HONOURS -> Keys.BOARD_NAME_HONOURS;
                };
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, name));
    }
}
