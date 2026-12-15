package com.uxplima.plots.domain.network;

import java.util.Objects;

public record Heard(long id, String sender, Change what, String about) {

    public Heard {
        Objects.requireNonNull(sender, "sender");
        Objects.requireNonNull(what, "what");
        Objects.requireNonNull(about, "about");
    }
}
