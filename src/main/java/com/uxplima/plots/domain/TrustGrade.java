package com.uxplima.plots.domain;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.NullMarked;

@NullMarked
public enum TrustGrade {
    BUILD,

    INTERACT,

    CONTAINER,

    SETTINGS;

    public static final Set<TrustGrade> ALL = Set.of(values());

    public static final Set<TrustGrade> DEFAULT = Set.of(BUILD, INTERACT);

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<TrustGrade> parse(String text) {
        for (TrustGrade grade : values()) {
            if (grade.key().equalsIgnoreCase(text.trim())) {
                return Optional.of(grade);
            }
        }
        return Optional.empty();
    }
}
