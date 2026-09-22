package com.uxplima.plots.application.port;

import java.util.function.BiConsumer;

import com.uxplima.plots.domain.network.Change;
import org.jspecify.annotations.NullMarked;

/**
 * The other servers running this plugin.
 *
 * <p>One seam, three transports: none, a table everybody polls, and a Redis channel. A server on its own
 * takes the first, which costs nothing at all and is what every server gets until an operator writes
 * otherwise.
 *
 * <p><b>Nothing sent here carries a value.</b> It carries what changed, and the receiving server reads the
 * row. A message with the plot's contents in it would be a second copy of the truth travelling beside the
 * first and arriving in a different order.
 *
 * <p><b>Nothing here may block.</b> Telling the others is the least important thing a claim does, and a
 * claim that waited on a network is a claim that hangs when the network does.
 */
@NullMarked
public interface Estate {

    /**
     * Tell the others something changed.
     *
     * @param about which thing, as an id the receiver can look up: a plot id, a contest id, or empty when
     *     the change is about everything of that kind
     */
    void tell(Change what, String about);

    /**
     * Hear what the others say.
     *
     * <p>A server never hears its own messages through this. Acting on your own is at best wasted work
     * and at worst a plot re-read from a row older than the one in memory.
     */
    void listen(BiConsumer<Change, String> onChange);

    /** Whether the wire is up, which the doctor reports and which is always true for a server on its own. */
    default boolean healthy() {
        return true;
    }

    /** What this transport is called, for the doctor's line. */
    String name();

    /**
     * Give back whatever this transport is holding.
     *
     * <p>A reload disables and enables the plugin again, so a transport that holds a connection, a thread
     * pool or a subscription leaks one of each per reload. <b>The channel transport held all three and
     * nothing ever closed it.</b> Dropping the reference is not enough: the client's own threads keep
     * running, the subscription keeps arriving, and the listeners it calls are closures over stores that
     * have been shut.
     *
     * <p>Not a default. A transport that holds nothing writes an empty body and says so in a line, which
     * is a decision somebody made; a default no-op is the same code with nobody having thought about it,
     * and the next transport to hold something inherits the leak.
     */
    void close();
}
