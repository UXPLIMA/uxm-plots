package com.uxplima.plots.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record Rating(PlotId plot, UUID voter, Stars stars, Map<String, Stars> byCategory, Instant when) {

    public Rating {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(stars, "stars");
        Objects.requireNonNull(when, "when");
        Objects.requireNonNull(byCategory, "byCategory");
        byCategory = Collections.unmodifiableMap(new LinkedHashMap<>(byCategory));
        if (!byCategory.isEmpty() && !stars.equals(roundedMean(byCategory))) {
            throw new IllegalArgumentException("a vote of " + stars.value() + " overall does not agree with"
                    + " what it says part by part, which would put one number in the gallery and another"
                    + " on the plot");
        }
    }

    public static Rating plain(PlotId plot, UUID voter, Stars stars, Instant when) {
        return new Rating(plot, voter, stars, Map.of(), when);
    }

    public static Rating scored(PlotId plot, UUID voter, Map<String, Stars> byCategory, Instant when) {
        Objects.requireNonNull(byCategory, "byCategory");
        if (byCategory.isEmpty()) {
            throw new IllegalArgumentException("a vote scored part by part has to have a part");
        }
        return new Rating(plot, voter, roundedMean(byCategory), byCategory, when);
    }

    public double score() {
        if (byCategory.isEmpty()) {
            return stars.value();
        }
        double total = 0.0d;
        for (Stars given : byCategory.values()) {
            total += given.value();
        }
        return total / byCategory.size();
    }

    public Rating scoring(String category, Stars given, Instant when) {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(given, "given");
        Map<String, Stars> parts = new LinkedHashMap<>(byCategory);
        parts.put(category, given);
        return scored(plot, voter, parts, when);
    }

    private static Stars roundedMean(Map<String, Stars> parts) {
        double total = 0.0d;
        for (Stars given : parts.values()) {
            total += given.value();
        }
        return Stars.parse((int) Math.round(total / parts.size()))
                .orElseThrow(() -> new IllegalArgumentException("a mean of stars is not a number of stars"));
    }
}
