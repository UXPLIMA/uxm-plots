package com.uxplima.plots.domain.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * How far through a shared, numbered list of messages a server has read.
 *
 * <p>For a transport where everybody reads the same numbered rows and has to remember where they were: a
 * table, and nothing else. <b>A channel does not want this</b>, and giving it one would be a defect rather
 * than an extra: a channel's ids are each server's own count, so two senders both reach five, and a shared
 * high water mark would swallow the second one's message for ever.
 *
 * <p>The mark moves whether or not a message was acted on, because a message skipped for being this
 * server's own is still a message that has been dealt with. Reading it again next pass would be reading it
 * for ever.
 *
 * <p>It starts wherever the list was when the server did. A server that has just loaded the whole database
 * would otherwise spend its first pass re-reading rows it already holds.
 *
 * <p>Not thread safe and does not need to be: one read at a time, on one lane.
 */
public final class Backlog {

    private long seen;

    /** @param from the newest id at the moment this server started */
    public Backlog(long from) {
        this.seen = from;
    }

    /** Which of these the server has not had, oldest first, and mark them all had. */
    public List<Heard> unseen(List<Heard> arrived) {
        Objects.requireNonNull(arrived, "arrived");
        List<Heard> fresh = new ArrayList<>();
        for (Heard one : arrived) {
            if (one.id() <= seen) {
                continue;
            }
            seen = Math.max(seen, one.id());
            fresh.add(one);
        }
        return List.copyOf(fresh);
    }

    /** The newest id dealt with, which is where the next read starts from. */
    public long seen() {
        return seen;
    }
}
