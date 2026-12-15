package com.uxplima.plots.domain.shop;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Unlock(UUID player, String kind, String entry, Instant boughtAt) {

    public Unlock {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(boughtAt, "boughtAt");
        if (kind.isBlank() || entry.isBlank()) {
            throw new IllegalArgumentException("an unlock has to say what it is");
        }
    }

    public boolean is(String otherKind, String otherEntry) {
        Objects.requireNonNull(otherKind, "otherKind");
        Objects.requireNonNull(otherEntry, "otherEntry");
        return kind.equalsIgnoreCase(otherKind) && entry.equalsIgnoreCase(otherEntry);
    }
}
