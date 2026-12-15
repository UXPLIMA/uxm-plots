package com.uxplima.plots.domain.social;

import java.util.Locale;

public enum Milestone {
    PUBLISHED,

    PLACED,

    LEVELLED;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
