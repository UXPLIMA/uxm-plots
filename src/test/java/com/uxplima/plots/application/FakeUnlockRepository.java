package com.uxplima.plots.application;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.uxplima.plots.application.port.UnlockRepository;
import com.uxplima.plots.domain.shop.Unlock;

/** Unlocks in a list, with no way to take one back, the way the real one has none. */
final class FakeUnlockRepository implements UnlockRepository {

    private final List<Unlock> held = new ArrayList<>();

    @Override
    public List<Unlock> of(UUID player) {
        return held.stream().filter(one -> one.player().equals(player)).toList();
    }

    @Override
    public boolean has(UUID player, String kind, String entry) {
        return of(player).stream().anyMatch(one -> one.is(kind, entry));
    }

    @Override
    public void save(Unlock unlock) {
        if (has(unlock.player(), unlock.kind(), unlock.entry())) {
            return;
        }
        held.add(unlock);
    }

    /** How many rows are held, which the tests read to prove nothing was written twice. */
    int size() {
        return held.size();
    }
}
