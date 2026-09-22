package com.uxplima.plots.application;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.uxplima.plots.application.port.SlotRepository;

/** Bought slots in a map, with no way to take one back, the way the real one has none. */
final class FakeSlotRepository implements SlotRepository {

    private final Map<UUID, Integer> held = new HashMap<>();

    @Override
    public int of(UUID player) {
        return held.getOrDefault(player, 0);
    }

    @Override
    public int add(UUID player, int slots) {
        if (slots < 1) {
            return of(player);
        }
        return held.merge(player, slots, Integer::sum);
    }

    @Override
    public int buyers() {
        return held.size();
    }
}
