package com.uxplima.plots.domain.network;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Whether a message is this server's own.
 *
 * <p>Every transport hands a publisher its own messages back: Redis pub/sub by design, and a table
 * because everybody reads the table. A server that acted on its own would re-read a plot from a row older
 * than the one it had just written, which is a rename lost seconds after it was made, on the server that
 * made it. It is invisible on one server and constant on four, which is the worst way for a defect to
 * behave.
 */
final class InboxTest {

    private static Heard from(long id, String sender) {
        return new Heard(id, sender, Change.PLOT, "creative:0;0");
    }

    @Test
    @DisplayName("a server's own messages are never handed on")
    void neverItsOwn() {
        assertThat(new Inbox("one").notMine(List.of(from(0, "one"), from(1, "one"))))
                .isEmpty();
    }

    @Test
    @DisplayName("somebody else's are")
    void somebodyElse() {
        assertThat(new Inbox("one").notMine(List.of(from(0, "two"))))
                .extracting(Heard::sender)
                .containsExactly("two");
    }

    @Test
    @DisplayName("our own do not hide theirs")
    void mixed() {
        assertThat(new Inbox("one").notMine(List.of(from(0, "one"), from(1, "two"), from(2, "one"))))
                .extracting(Heard::id)
                .containsExactly(1L);
    }

    @Test
    @DisplayName("a name that only differs in case is somebody else")
    void adifferentName() {
        // Server names come off a configuration file, and two servers named "Lobby" and "lobby" are two
        // servers. Matching loosely here would silently stop one of them hearing the other.
        assertThat(new Inbox("lobby").notMine(List.of(from(0, "Lobby")))).hasSize(1);
    }

    @Test
    @DisplayName("nothing arriving is nothing handed on")
    void nothing() {
        assertThat(new Inbox("one").notMine(List.of())).isEmpty();
    }
}
