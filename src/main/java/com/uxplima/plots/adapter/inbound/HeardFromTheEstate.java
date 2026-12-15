package com.uxplima.plots.adapter.inbound;

import java.util.Objects;

import com.uxplima.plots.domain.network.Change;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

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

    public java.util.function.BiConsumer<Change, String> asListener() {
        return this::heard;
    }
}
