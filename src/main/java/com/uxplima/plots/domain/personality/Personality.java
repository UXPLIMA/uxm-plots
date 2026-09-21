package com.uxplima.plots.domain.personality;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * What a plot feels like to stand in.
 *
 * <p>Four choices, all of them off by default and every one of them a name out of the operator's
 * catalogue rather than a value. The plugin ships no disc, no particle and no hour: it ships the machinery
 * and the operator writes what a server has.
 *
 * <p>Nothing here is a fact about the world. Every one of these four is sent to the players standing in the
 * plot, and the world's own time, weather and sound go on exactly as they were. A plot that made it rain
 * would be a plot that made it rain on the farm next door.
 *
 * <p>Empty means "whatever the server is doing", which is what a plot with nothing chosen should be, and it
 * is also what a plot goes back to when the operator takes an entry out of the catalogue. A name nothing
 * answers is not an error: it is a choice that is no longer on offer, and the plot quietly stops playing it
 * rather than refusing to load.
 */
public record Personality(
        @Nullable String music,
        @Nullable String ambience,
        @Nullable String time,
        @Nullable String weather) {

    /** A plot that sounds and looks like the world around it. */
    public static final Personality PLAIN = new Personality(null, null, null, null);

    public Personality {
        music = blankToNull(music);
        ambience = blankToNull(ambience);
        time = blankToNull(time);
        weather = blankToNull(weather);
    }

    /** What the owner chose to play here, when they chose anything. */
    public Optional<String> chosenMusic() {
        return Optional.ofNullable(music);
    }

    /** What drifts about in the air here. */
    public Optional<String> chosenAmbience() {
        return Optional.ofNullable(ambience);
    }

    /** What hour it is here, for the people standing in it. */
    public Optional<String> chosenTime() {
        return Optional.ofNullable(time);
    }

    /** What the sky is doing here, for the people standing in it. */
    public Optional<String> chosenWeather() {
        return Optional.ofNullable(weather);
    }

    /** Whether anything at all has been chosen, which is what decides if a plot needs sending anything. */
    public boolean isPlain() {
        return music == null && ambience == null && time == null && weather == null;
    }

    /** The same, with one thing different. A null takes that choice off. */
    public Personality with(Kind kind, @Nullable String chosen) {
        Objects.requireNonNull(kind, "kind");
        return switch (kind) {
            case MUSIC -> new Personality(chosen, ambience, time, weather);
            case AMBIENCE -> new Personality(music, chosen, time, weather);
            case TIME -> new Personality(music, ambience, chosen, weather);
            case WEATHER -> new Personality(music, ambience, time, chosen);
        };
    }

    /** What this plot chose of one kind. */
    public Optional<String> of(Kind kind) {
        Objects.requireNonNull(kind, "kind");
        return switch (kind) {
            case MUSIC -> chosenMusic();
            case AMBIENCE -> chosenAmbience();
            case TIME -> chosenTime();
            case WEATHER -> chosenWeather();
        };
    }

    private static @Nullable String blankToNull(@Nullable String written) {
        return written == null || written.isBlank() ? null : written.trim();
    }
}
