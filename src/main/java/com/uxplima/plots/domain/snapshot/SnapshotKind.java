package com.uxplima.plots.domain.snapshot;

import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

@NullMarked
public enum SnapshotKind {
    TAKEN,

    SCHEDULED,

    FORCED;

    public boolean automatic() {
        return this != TAKEN;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SnapshotKind of(String name) {
        Objects.requireNonNull(name, "name");
        String lowered = name.toLowerCase(Locale.ROOT);
        for (SnapshotKind kind : values()) {
            if (kind != TAKEN && lowered.endsWith("-" + kind.id())) {
                return kind;
            }
        }
        return TAKEN;
    }
}
