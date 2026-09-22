package com.uxplima.plots.adapter.outbound.network;

import java.util.function.BiConsumer;

import com.uxplima.plots.application.port.Estate;
import com.uxplima.plots.domain.network.Change;
import org.jspecify.annotations.NullMarked;

/**
 * A server on its own.
 *
 * <p>The shipped transport, and what most servers run for ever. Telling nobody costs one method call that
 * does nothing, which is the right price for a feature a single server does not use.
 *
 * <p>It exists rather than a null because every caller would otherwise have its own check, written
 * slightly differently, and the one written wrongly would be a claim that throws on a server with no
 * network.
 */
@NullMarked
public final class AloneEstate implements Estate {

    @Override
    public void tell(Change what, String about) {
        // Nobody to tell.
    }

    @Override
    public void listen(BiConsumer<Change, String> onChange) {
        // Nobody to hear.
    }

    @Override
    public String name() {
        return "none";
    }

    /** Nothing is held, because a server on its own opens nothing. */
    @Override
    public void close() {
        // Deliberately empty. Written out rather than inherited so that the next transport to hold
        // something has to answer the question rather than get the answer for free.
    }
}
