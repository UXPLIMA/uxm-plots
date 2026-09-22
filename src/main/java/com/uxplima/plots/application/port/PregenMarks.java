package com.uxplima.plots.application.port;

import org.jspecify.annotations.NullMarked;

/**
 * How far each world has got with generating ahead.
 *
 * <p>One number per world, and it is the only thing about this job that is written down. Which chunk that
 * number means is worked out, so a mark that is a little behind costs a few chunks that load in an instant
 * because they are already there, and a mark that is lost costs a run that starts again rather than a world
 * with a hole in it.
 */
@NullMarked
public interface PregenMarks {

    /** How many steps of the walk this world has done, or none when it has never run. */
    long doneIn(String world);

    /** Write down how far it has got. */
    void remember(String world, long done);
}
