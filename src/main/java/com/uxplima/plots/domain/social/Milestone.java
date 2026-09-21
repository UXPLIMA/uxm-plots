package com.uxplima.plots.domain.social;

import java.util.Locale;

/**
 * The three things worth telling a follower about.
 *
 * <p>Three and no more, and the shortness is the feature. A follow that told somebody every time a builder
 * placed a block would be muted within a day, and a mute is indistinguishable from an unfollow to everybody
 * except the person who wanted to hear about the one thing that mattered.
 *
 * <p>Each of them is a moment the builder chose or earned, which is why each is worth a line: naming a
 * build is them saying it is finished, a contest place is other people saying it was good, and a level is
 * the same said over months.
 */
public enum Milestone {

    /** They named a build, which is a builder saying it is finished. */
    PUBLISHED,

    /** They placed in a contest. */
    PLACED,

    /** One of their plots reached a new level. */
    LEVELLED;

    /** The id a config block is keyed by, which is the name lowered. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
