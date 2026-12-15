package com.uxplima.plots.application.port;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@FunctionalInterface
@NullMarked
public interface NoteFilter {

    NoteFilter EVERYTHING = Optional::of;

    Optional<String> passed(String note);

    static NoteFilter orEverything(@org.jspecify.annotations.Nullable NoteFilter found) {
        return Objects.requireNonNullElse(found, EVERYTHING);
    }
}
