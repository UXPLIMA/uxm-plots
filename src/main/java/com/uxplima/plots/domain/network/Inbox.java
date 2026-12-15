package com.uxplima.plots.domain.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class Inbox {

    private final String me;

    public Inbox(String me) {
        this.me = Objects.requireNonNull(me, "me");
    }

    public List<Heard> notMine(List<Heard> arrived) {
        Objects.requireNonNull(arrived, "arrived");
        List<Heard> theirs = new ArrayList<>();
        for (Heard one : arrived) {
            if (!me.equals(one.sender())) {
                theirs.add(one);
            }
        }
        return List.copyOf(theirs);
    }
}
