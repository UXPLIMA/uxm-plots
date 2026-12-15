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

@NullMarked
public final class ChannelEstate implements Estate {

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

    @Override
    public void close() {
        listeners.clear();
        bus.close();
    }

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
        Change.parse(parts[2]).ifPresent(what -> deliver(new Heard(id, sender, what, about)));
    }

    private void deliver(Heard one) {
        for (Heard mine : inbox.notMine(List.of(one))) {
            for (BiConsumer<Change, String> listener : listeners) {
                try {
                    listener.accept(mine.what(), mine.about());
                } catch (RuntimeException broken) {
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
