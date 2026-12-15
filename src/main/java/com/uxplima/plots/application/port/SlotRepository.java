package com.uxplima.plots.application.port;

import java.util.UUID;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface SlotRepository {

    int of(UUID player);

    int add(UUID player, int slots);

    int buyers();
}
