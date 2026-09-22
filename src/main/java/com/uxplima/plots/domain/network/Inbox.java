package com.uxplima.plots.domain.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Whether a message is this server's own.
 *
 * <p><b>Every transport hands a publisher its own messages back.</b> Redis pub/sub does it by design, and
 * a table everybody reads does it because everybody reads the table. A server that acted on its own would
 * re-read a plot from a row older than the one it had just written, which is a rename lost seconds after
 * it was made, on the server that made it. Invisible on one server and constant on four.
 *
 * <p>It is one line and it is its own type because it is true of every transport, and the third one
 * somebody writes will be written by somebody who has not read this paragraph.
 */
public final class Inbox {

    private final String me;

    public Inbox(String me) {
        this.me = Objects.requireNonNull(me, "me");
    }

    /** Which of these were said by somebody else. */
    public List<Heard> notMine(List<Heard> arrived) {
        Objects.requireNonNull(arrived, "arrived");
        List<Heard> theirs = new ArrayList<>();
        for (Heard one : arrived) {
            if (!me.equals(one.sender())) {
                theirs.add(one);
            }
        }
        return List.copyOf(theirs);
    }
}
