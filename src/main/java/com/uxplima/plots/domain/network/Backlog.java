package com.uxplima.plots.domain.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class Backlog {

    private long seen;

    public Backlog(long from) {
        this.seen = from;
    }

    public List<Heard> unseen(List<Heard> arrived) {
        Objects.requireNonNull(arrived, "arrived");
        List<Heard> fresh = new ArrayList<>();
        for (Heard one : arrived) {
            if (one.id() <= seen) {
                continue;
            }
            seen = Math.max(seen, one.id());
            fresh.add(one);
        }
        return List.copyOf(fresh);
    }

    public long seen() {
        return seen;
    }
}
