package com.uxplima.plots.domain.personality;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * What a plot feels like to stand in.
 *
 * <p>Five choices, all of them off by default and every one of them a name out of the operator's
 * catalogue rather than a value. The plugin ships no disc, no particle, no hour and no theme: it ships the
 * machinery and the operator writes what a server has.
 *
 * <p>Four of the five are sent to the players standing in the plot, and the world's own time, weather and
 * sound go on exactly as they were. A plot that made it rain would be a plot that made it rain on the farm
 * next door.
 *
 * <p>The fifth is the hologram theme, and it is the other way round: it is not sent to anybody and it
 * changes the sign that everybody outside the plot reads. It is here because it is the same kind of
 * choice, made by the owner out of the operator's catalogue, and requirement seventy one sells it on the
 * same shelf as the other four.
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
        @Nullable String weather,
        @Nullable String hologram) {

    /** A plot that sounds and looks like the world around it. */
    public static final Personality PLAIN = new Personality(null, null, null, null, null);

    public Personality {
        music = blankToNull(music);
        ambience = blankToNull(ambience);
        time = blankToNull(time);
        weather = blankToNull(weather);
        hologram = blankToNull(hologram);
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

    /**
     * Which theme the sign over this plot is drawn in, when the owner chose one.
     *
     * <p>Not sent to anybody, unlike the other four. It is read where the sign is built, which is why
     * nothing in the four that are sent has to know it exists.
     */
    public Optional<String> chosenHologram() {
        return Optional.ofNullable(hologram);
    }

    /** Whether anything at all has been chosen, which is what decides if a plot needs storing at all. */
    public boolean isPlain() {
        return music == null && ambience == null && time == null && weather == null && hologram == null;
    }

    /**
     * Whether any of this is something a player standing here is sent.
     *
     * <p>Four of the five are, and the hologram theme is not: it changes the sign that everybody outside
     * the plot reads. Asked apart from {@link #isPlain()} because the two questions stopped being the
     * same question the day the fifth choice arrived, and the one that noticed was a count in the doctor
     * saying how many people are being sent something. A plot whose owner had only picked a theme would
     * have had every visitor counted as being sent something, and sent nothing.
     */
    public boolean sendsAnything() {
        return music != null || ambience != null || time != null || weather != null;
    }

    /** The same, with one thing different. A null takes that choice off. */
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

    /** What this plot chose of one kind. */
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
