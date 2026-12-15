package com.uxplima.plots.application.port;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface PregenMarks {

    long doneIn(String world);

    void remember(String world, long done);
}
