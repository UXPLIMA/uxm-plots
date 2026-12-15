package com.uxplima.plots.domain.world;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record ForcedGameMode(Mode mode, List<String> onEntering, List<String> onLeaving) {

    public static final ForcedGameMode NONE = new ForcedGameMode(Mode.NONE, List.of(), List.of());

    public ForcedGameMode {
        Objects.requireNonNull(mode, "mode");
        onEntering = List.copyOf(Objects.requireNonNull(onEntering, "onEntering"));
        onLeaving = List.copyOf(Objects.requireNonNull(onLeaving, "onLeaving"));
    }

    public boolean forces() {
        return mode != Mode.NONE;
    }

    public enum Mode {
        NONE,

        SURVIVAL,
        CREATIVE,
        ADVENTURE,
        SPECTATOR;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<Mode> parse(String raw) {
            Objects.requireNonNull(raw, "raw");
            String wanted = raw.trim().toUpperCase(Locale.ROOT);
            if (wanted.isEmpty()) {
                return Optional.of(NONE);
            }
            for (Mode mode : values()) {
                if (mode.name().equals(wanted)) {
                    return Optional.of(mode);
                }
            }
            return Optional.empty();
        }
    }
}
