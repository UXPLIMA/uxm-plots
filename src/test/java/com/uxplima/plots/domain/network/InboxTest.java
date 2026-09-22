package com.uxplima.plots.domain.network;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * What a server does with what it has just read off the wire.
 *
 * <p>The first case is the one this whole transport turns on. Every transport hands a publisher its own
 * messages back: Redis pub/sub by design, and a table because everybody reads the table. A server that
 * acted on its own would re-read a plot from a row older than the one it had just written, which is a
 * rename lost seconds after it was made, on the server that made it. It is the kind of defect that is
 * invisible on one server and constant on four.
 */
final class InboxTest {

    private static Heard from(long id, String sender) {
        return new Heard(id, sender, Change.PLOT, "creative:0;0");
    }

    @Nested
    @DisplayName("a server's own messages")
    final class ItsOwn {

        @Test
        @DisplayName("are never acted on")
        void neverActedOn() {
            Inbox inbox = new Inbox("one", -1L);

            assertThat(inbox.sift(List.of(from(0, "one"), from(1, "one")))).isEmpty();
        }

        @Test
        @DisplayName("still move the mark, because they have been dealt with")
        void stillCounted() {
            Inbox inbox = new Inbox("one", -1L);

            inbox.sift(List.of(from(0, "one"), from(1, "one")));

            assertThat(inbox.seen())
                    .describedAs("a message skipped for being this server's own is a message that has"
                            + " been dealt with, and reading it again next pass would be reading it"
                            + " for ever")
                    .isEqualTo(1L);
        }

        @Test
        @DisplayName("do not hide somebody else's")
        void othersStillArrive() {
            Inbox inbox = new Inbox("one", -1L);

            assertThat(inbox.sift(List.of(from(0, "one"), from(1, "two"), from(2, "one"))))
                    .extracting(Heard::id)
                    .containsExactly(1L);
        }
    }

    @Nested
    @DisplayName("what has already been had")
    final class Already {

        @Test
        @DisplayName("is never had twice")
        void onceEach() {
            Inbox inbox = new Inbox("one", -1L);
            List<Heard> arrived = List.of(from(0, "two"), from(1, "two"));

            assertThat(inbox.sift(arrived)).hasSize(2);
            assertThat(inbox.sift(arrived)).isEmpty();
        }

        @Test
        @DisplayName("includes everything before this server started")
        void nothingBeforeTheBoot() {
            // A server that has just loaded the whole database. Replaying what happened before it would
            // be re-reads that all find the rows it already holds.
            Inbox inbox = new Inbox("late", 40L);

            assertThat(inbox.sift(List.of(from(38, "two"), from(39, "two"), from(41, "two"))))
                    .extracting(Heard::id)
                    .containsExactly(41L);
        }
    }

    @Test
    @DisplayName("what arrives is handed on oldest first")
    void inOrder() {
        Inbox inbox = new Inbox("one", -1L);

        assertThat(inbox.sift(List.of(
                        new Heard(0, "two", Change.PLOT, "first"),
                        new Heard(1, "two", Change.VOTE, "second"),
                        new Heard(2, "three", Change.CONTEST, "third"))))
                .extracting(Heard::about)
                .containsExactly("first", "second", "third");
    }

    @Test
    @DisplayName("nothing arriving leaves the mark where it was")
    void nothingArriving() {
        Inbox inbox = new Inbox("one", 7L);

        assertThat(inbox.sift(List.of())).isEmpty();
        assertThat(inbox.seen()).isEqualTo(7L);
    }

    @Test
    @DisplayName("a message that arrives out of order does not drag the mark backwards")
    void outOfOrder() {
        Inbox inbox = new Inbox("one", -1L);
        inbox.sift(List.of(from(9, "two")));

        // A row with a lower id turning up afterwards is a server whose clock or counter disagreed. It is
        // skipped rather than replayed, and the mark stays where it was.
        assertThat(inbox.sift(List.of(from(4, "two")))).isEmpty();
        assertThat(inbox.seen()).isEqualTo(9L);
    }
}
