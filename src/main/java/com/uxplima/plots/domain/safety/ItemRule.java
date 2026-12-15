package com.uxplima.plots.domain.safety;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public enum ItemRule {
    CRASH_BOOK,

    BROKEN_FIREWORK,

    ILLEGAL_STACK,

    UNBREAKABLE,

    SUSPICIOUS_POTION,

    OVERPOWERED_ATTRIBUTE,

    CUSTOM_SKULL;

    public String id() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static Optional<ItemRule> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (ItemRule rule : values()) {
            if (rule.name().equals(wanted)) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }
}
