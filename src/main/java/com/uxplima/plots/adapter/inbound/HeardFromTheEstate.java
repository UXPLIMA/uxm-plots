package com.uxplima.plots.adapter.inbound;

import java.util.Objects;

import com.uxplima.plots.domain.network.Change;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Doing something about what another server said.
 *
 * <p>Every answer here is the same shape: read it again. A message says what changed and never what it
 * changed to, so the only thing to do about one is to go and look, and the database is the thing that
 * already knows.
 *
 * <p>That is why this class is short and why it will stay short. A handler that tried to apply a value it
 * was handed would be a second writer racing the first, and the two would disagree the first time somebody
 * claimed and renamed a plot in the same second.
 *
 * <p>It runs on the async lane, because every one of these reads the storage.
 */
@NullMarked
public final class HeardFromTheEstate {

    private final Runnable rereadPlots;
    private final Runnable rereadVotes;
    private final Runnable rereadContests;
    private final Runnable rereadPurses;
    private final Logger logger;

    public HeardFromTheEstate(
            Runnable rereadPlots, Runnable rereadVotes, Runnable rereadContests, Runnable rereadPurses, Logger logger) {
        this.rereadPlots = Objects.requireNonNull(rereadPlots, "rereadPlots");
        this.rereadVotes = Objects.requireNonNull(rereadVotes, "rereadVotes");
        this.rereadContests = Objects.requireNonNull(rereadContests, "rereadContests");
        this.rereadPurses = Objects.requireNonNull(rereadPurses, "rereadPurses");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** What to do about one change. */
    public void heard(Change what, String about) {
        Objects.requireNonNull(what, "what");
        Objects.requireNonNull(about, "about");
        logger.debug("event=change_heard kind={} about={}", what.id(), about);
        switch (what) {
            case PLOT -> rereadPlots.run();
            case VOTE -> rereadVotes.run();
            case CONTEST -> rereadContests.run();
            case PURSE -> rereadPurses.run();
        }
    }

    /** The listener shape the transport wants. */
    public java.util.function.BiConsumer<Change, String> asListener() {
        return this::heard;
    }
}
