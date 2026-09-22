package com.uxplima.plots.adapter.outbound.network;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;

import com.uxplima.plots.application.port.Estate;
import com.uxplima.plots.domain.network.Change;
import com.uxplima.plots.domain.network.Heard;
import com.uxplima.plots.domain.network.Inbox;
import com.uxplima.uxmlib.redis.RedisBus;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * The other servers, through a Redis channel.
 *
 * <p>The same seam and the same rules as the table, over a wire that arrives in milliseconds instead of a
 * poll. Everything worth getting wrong about it is the same and is decided in the same place: what travels
 * is what changed and never what it changed to, and a server never acts on its own.
 *
 * <p>Redis pub/sub hands a publisher its own messages back, so the skipping matters here as much as it
 * does over a table, and it is the same {@link Inbox} doing it.
 *
 * <p><b>There is no backlog here, and that is not an omission.</b> A channel delivers each subscriber each
 * frame exactly once, so there is nothing to remember. The table's high water mark would be actively wrong:
 * these ids are each server's own count, so two senders both reach five, and a shared mark would swallow
 * the second one's message for ever. The id on a frame is here to be read in a log and nothing else.
 *
 * <p>A frame this release cannot read is dropped. An older jar listening to a newer estate must skip what
 * it does not understand, not fall over: the whole point of a network transport is that the servers on it
 * can be upgraded one at a time.
 */
@NullMarked
public final class ChannelEstate implements Estate {

    /** What separates the three parts of a frame. Not a character an id or a kind can hold. */
    private static final String SEPARATOR = "\u0000";

    private final RedisBus bus;
    private final String channel;
    private final String me;
    private final Logger logger;

    private final Inbox inbox;
    private final AtomicLong nextId = new AtomicLong(0L);
    private final List<BiConsumer<Change, String>> listeners = new ArrayList<>();

    public ChannelEstate(RedisBus bus, String channel, String me, Logger logger) {
        this.bus = Objects.requireNonNull(bus, "bus");
        this.channel = Objects.requireNonNull(channel, "channel");
        this.me = Objects.requireNonNull(me, "me");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.inbox = new Inbox(me);
    }

    /** Start listening. Called once, at boot. */
    public void start() {
        bus.subscribe(channel, this::heard);
    }

    @Override
    public void tell(Change what, String about) {
        Objects.requireNonNull(what, "what");
        Objects.requireNonNull(about, "about");
        String frame = nextId.getAndIncrement() + SEPARATOR + me + SEPARATOR + what.id() + SEPARATOR + about;
        bus.publish(channel, frame.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void listen(BiConsumer<Change, String> onChange) {
        Objects.requireNonNull(onChange, "onChange");
        listeners.add(onChange);
    }

    @Override
    public boolean healthy() {
        return bus.healthy();
    }

    @Override
    public String name() {
        return "redis";
    }

    /**
     * Let the channel go.
     *
     * <p>The listeners are dropped before the bus is closed, so a frame that is already on its way up from
     * the client's thread reaches nobody. Those listeners hold the stores this plugin is in the middle of
     * shutting, and one of them reading a closed pool is the failure this order exists to avoid.
     */
    @Override
    public void close() {
        listeners.clear();
        bus.close();
    }

    /**
     * One frame off the wire.
     *
     * <p>Arrives on the client's own pub/sub thread, which owns no region and must not be held. Nothing
     * here does more than read four fields and hand them on; what the listeners do with them is their
     * business and they are already on the async lane by then.
     */
    private void heard(byte[] frame) {
        String[] parts = new String(frame, StandardCharsets.UTF_8).split(SEPARATOR, 4);
        if (parts.length != 4) {
            logger.warn("event=change_frame_unreadable parts={}", parts.length);
            return;
        }
        long id;
        try {
            id = Long.parseLong(parts[0]);
        } catch (NumberFormatException notANumber) {
            logger.warn("event=change_frame_unreadable reason=id");
            return;
        }
        String sender = parts[1];
        String about = parts[3];
        // A kind this release does not know is dropped rather than carried. An older jar listening to a
        // newer estate skips what it does not understand, which is what lets servers be upgraded one at
        // a time.
        Change.parse(parts[2]).ifPresent(what -> deliver(new Heard(id, sender, what, about)));
    }

    private void deliver(Heard one) {
        // The same skipping as the table. Redis hands a publisher its own messages back, so a server that
        // acted on its own would re-read a plot from a row older than the one it had just written.
        for (Heard mine : inbox.notMine(List.of(one))) {
            for (BiConsumer<Change, String> listener : listeners) {
                try {
                    listener.accept(mine.what(), mine.about());
                } catch (RuntimeException broken) {
                    // One listener failing must not cost the others their message, and must not throw on
                    // the client's own thread, which would take the subscription down with it.
                    logger.warn(
                            "event=change_listener_failed kind={} about={}",
                            mine.what().id(),
                            mine.about(),
                            broken);
                }
            }
        }
    }
}
