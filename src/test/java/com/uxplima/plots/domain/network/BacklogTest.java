package com.uxplima.plots.domain.network;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * How far through a shared, numbered list of messages a server has read.
 *
 * <p>For the table, and only the table. A channel delivers each frame once and its ids are each server's
 * own count, so a shared high water mark there would swallow the second sender to reach any given number.
 * That is written down in {@link Backlog}'s own words and the reason this is a separate type from the one
 * that skips a server's own messages.
 */
final class BacklogTest {

    private static Heard at(long id) {
        return new Heard(id, "two", Change.PLOT, "creative:0;0");
    }

    @Test
    @DisplayName("nothing is had twice")
    void onceEach() {
        Backlog backlog = new Backlog(-1L);
        List<Heard> arrived = List.of(at(0), at(1));

        assertThat(backlog.unseen(arrived)).hasSize(2);
        assertThat(backlog.unseen(arrived)).isEmpty();
    }

    @Test
    @DisplayName("everything before the server started has already been had")
    void nothingBeforeTheBoot() {
        // A server that has just loaded the whole database. Replaying what happened before it would be
        // re-reads that all find the rows it already holds.
        Backlog backlog = new Backlog(40L);

        assertThat(backlog.unseen(List.of(at(38), at(39), at(41))))
                .extracting(Heard::id)
                .containsExactly(41L);
    }

    @Test
    @DisplayName("the mark moves for everything, including what a caller then drops")
    void themarkMovesForEverything() {
        Backlog backlog = new Backlog(-1L);

        backlog.unseen(List.of(at(0), at(1), at(2)));

        // The caller drops this server's own messages after this, and those are still messages that have
        // been dealt with. A mark that only moved for the ones acted on would read them for ever.
        assertThat(backlog.seen()).isEqualTo(2L);
    }

    @Test
    @DisplayName("an id arriving out of order does not drag the mark backwards")
    void outOfOrder() {
        Backlog backlog = new Backlog(-1L);
        backlog.unseen(List.of(at(9)));

        assertThat(backlog.unseen(List.of(at(4)))).isEmpty();
        assertThat(backlog.seen()).isEqualTo(9L);
    }

    @Test
    @DisplayName("nothing arriving leaves the mark where it was")
    void nothingArriving() {
        Backlog backlog = new Backlog(7L);

        assertThat(backlog.unseen(List.of())).isEmpty();
        assertThat(backlog.seen()).isEqualTo(7L);
    }
}
