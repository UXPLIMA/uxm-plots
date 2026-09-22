package com.uxplima.plots.domain.network;

import java.util.Objects;

/**
 * One thing another server said, as it came off the wire.
 *
 * @param id where it sits in the order, so a reader knows what it has already had
 * @param sender which server said it, so a reader can skip its own
 * @param what which kind of change
 * @param about which thing changed, or empty when it is about everything of that kind
 */
public record Heard(long id, String sender, Change what, String about) {

    public Heard {
        Objects.requireNonNull(sender, "sender");
        Objects.requireNonNull(what, "what");
        Objects.requireNonNull(about, "about");
    }
}
