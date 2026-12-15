package com.uxplima.plots.domain.personality;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

public record Personality(
        @Nullable String music,
        @Nullable String ambience,
        @Nullable String time,
        @Nullable String weather,
        @Nullable String hologram) {

    public static final Personality PLAIN = new Personality(null, null, null, null, null);

    public Personality {
        music = blankToNull(music);
        ambience = blankToNull(ambience);
        time = blankToNull(time);
        weather = blankToNull(weather);
        hologram = blankToNull(hologram);
    }

    public Optional<String> chosenMusic() {
        return Optional.ofNullable(music);
    }

    public Optional<String> chosenAmbience() {
        return Optional.ofNullable(ambience);
    }

    public Optional<String> chosenTime() {
        return Optional.ofNullable(time);
    }

    public Optional<String> chosenWeather() {
        return Optional.ofNullable(weather);
    }

    public Optional<String> chosenHologram() {
        return Optional.ofNullable(hologram);
    }

    public boolean isPlain() {
        return music == null && ambience == null && time == null && weather == null && hologram == null;
    }

    public boolean sendsAnything() {
        return music != null || ambience != null || time != null || weather != null;
    }

    public Personality with(Kind kind, @Nullable String chosen) {
        Objects.requireNonNull(kind, "kind");
        return switch (kind) {
            case MUSIC -> new Personality(chosen, ambience, time, weather, hologram);
            case AMBIENCE -> new Personality(music, chosen, time, weather, hologram);
            case TIME -> new Personality(music, ambience, chosen, weather, hologram);
            case WEATHER -> new Personality(music, ambience, time, chosen, hologram);
            case HOLOGRAM -> new Personality(music, ambience, time, weather, chosen);
        };
    }

    public Optional<String> of(Kind kind) {
        Objects.requireNonNull(kind, "kind");
        return switch (kind) {
            case MUSIC -> chosenMusic();
            case AMBIENCE -> chosenAmbience();
            case TIME -> chosenTime();
            case WEATHER -> chosenWeather();
            case HOLOGRAM -> chosenHologram();
        };
    }

    private static @Nullable String blankToNull(@Nullable String written) {
        return written == null || written.isBlank() ? null : written.trim();
    }
}
