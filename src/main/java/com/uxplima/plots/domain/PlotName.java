package com.uxplima.plots.domain;

import java.util.Objects;

import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotName {

    private final String value;

    private PlotName(String value) {
        this.value = value;
    }

    public static PlotName of(String raw, int maxLength) {
        Objects.requireNonNull(raw, "raw");
        if (maxLength < 1) {
            throw new IllegalArgumentException("a name cannot be limited to " + maxLength + " characters");
        }
        String trimmed = raw.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("a plot name cannot be blank");
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException("a plot name takes " + maxLength + " characters at most");
        }
        for (int index = 0; index < trimmed.length(); index++) {
            char character = trimmed.charAt(index);
            if (Character.isISOControl(character)) {
                throw new IllegalArgumentException("a plot name cannot hold a control character");
            }
            if (character == '<' || character == '>') {
                throw new IllegalArgumentException("a plot name cannot hold '<' or '>'");
            }
            if (character == '§' || character == '&') {
                throw new IllegalArgumentException("a plot name cannot hold a colour code");
            }
        }
        return new PlotName(trimmed);
    }

    public String value() {
        return value;
    }

    public String searchKey() {
        return value.toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PlotName name && value.equals(name.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
