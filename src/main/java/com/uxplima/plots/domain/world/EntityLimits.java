package com.uxplima.plots.domain.world;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record EntityLimits(int perTypeDefault, int total, Map<String, Integer> perType) {

    public EntityLimits {
        Objects.requireNonNull(perType, "perType");
        if (perTypeDefault < 0) {
            throw new IllegalArgumentException("entities.default cannot be negative, got " + perTypeDefault);
        }
        if (total < 0) {
            throw new IllegalArgumentException("entities.total cannot be negative, got " + total);
        }
        Map<String, Integer> folded = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, Integer> named : perType.entrySet()) {
            if (named.getValue() < 0) {
                throw new IllegalArgumentException(
                        "the limit for " + named.getKey() + " cannot be negative, got " + named.getValue());
            }
            folded.put(named.getKey().toUpperCase(Locale.ROOT), named.getValue());
        }
        perType = Map.copyOf(folded);
    }

    public static EntityLimits none() {
        return new EntityLimits(0, 0, Map.of());
    }

    public int forType(String type) {
        Objects.requireNonNull(type, "type");
        return perType.getOrDefault(type.toUpperCase(Locale.ROOT), perTypeDefault);
    }

    public boolean limitsAnything() {
        return total > 0 || perTypeDefault > 0 || perType.values().stream().anyMatch(limit -> limit > 0);
    }
}
