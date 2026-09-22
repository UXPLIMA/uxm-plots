package com.uxplima.plots.domain.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * What a server does with what it has just read off the wire.
 *
 * <p>Two decisions, and both of them are the kind that is wrong in production and right in every test
 * anybody thinks to write. They are here, away from the SQL, so they can be argued about.
 *
 * <p><b>A server never acts on its own message.</b> Every transport hands a publisher its own messages
 * back: Redis pub/sub does it by design, and a table everybody reads does it because everybody reads the
 * table. A server that acted on its own would re-read a plot from a row older than the one it had just
 * written, which is a rename lost seconds after it was made, on the server that made it.
 *
 * <p><b>Nothing is acted on twice.</b> The high water mark moves whether or not a message was acted on,
 * because a message skipped for being this server's own is still a message that has been dealt with.
 *
 * <p>It is not thread safe and does not need to be: one poll at a time, on one lane.
 */
public final class Inbox {

    private final String me;

    private long seen;

    /**
     * @param me what this server calls itself on the wire
     * @param from the newest id at the moment this server started, so nothing before it is replayed. A
     *     server that has just loaded the whole database would otherwise spend its first pass re-reading
     *     rows it already holds.
     */
    public Inbox(String me, long from) {
        this.me = Objects.requireNonNull(me, "me");
        this.seen = from;
    }

    /** Which of these this server should act on, oldest first. */
    public List<Heard> sift(List<Heard> arrived) {
        Objects.requireNonNull(arrived, "arrived");
        List<Heard> mine = new ArrayList<>();
        for (Heard one : arrived) {
            if (one.id() <= seen) {
                continue;
            }
            seen = Math.max(seen, one.id());
            if (me.equals(one.sender())) {
                continue;
            }
            mine.add(one);
        }
        return List.copyOf(mine);
    }

    /** The newest id this server has dealt with, which is where the next read starts from. */
    public long seen() {
        return seen;
    }
}
