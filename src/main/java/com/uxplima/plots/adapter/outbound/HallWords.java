package com.uxplima.plots.adapter.outbound;

import java.time.Clock;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.jspecify.annotations.NullMarked;

/**
 * What this plugin can say about a build it has kept, in one vocabulary.
 *
 * <p>The same shape as {@link PlotWords} and for the same reason: the names and the answers are one
 * structure rather than a list beside a switch, so a name cannot be offered and left unanswered, and an
 * answer cannot exist under a name nothing offers.
 *
 * <p>A separate vocabulary rather than more names in {@link PlotWords}, because the two are about
 * different things. {@code plot_owner} is whoever holds a plot today; {@code hall_builder} is whoever built
 * the thing that won, and on a plot that has changed hands those are two different people. One vocabulary
 * covering both would be one word that means two things, which is exactly what the one-vocabulary rule
 * exists to stop.
 *
 * <p>Everything is read from memory. The archive is loaded at boot and never changes except when a contest
 * closes.
 */
@NullMarked
public final class HallWords {

    /** What separates one builder from the next on a line. */
    private static final String BUILDER_SEPARATOR = ", ";

    private final PlotRepository plots;
    private final Function<UUID, String> names;
    private final Clock clock;
    private final Map<String, Function<ArchivedBuild, String>> answers;

    public HallWords(PlotRepository plots, Function<UUID, String> names, Clock clock) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.names = Objects.requireNonNull(names, "names");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.answers = built();
    }

    /** Every name this plugin answers about a kept build, in the order they are worth reading. */
    public List<String> names() {
        return List.copyOf(answers.keySet());
    }

    /** What {@code name} says about {@code build}, or empty when it is not a name this plugin knows. */
    public String of(ArchivedBuild build, String name) {
        Objects.requireNonNull(build, "build");
        Objects.requireNonNull(name, "name");
        Function<ArchivedBuild, String> answer = answers.get(name);
        return answer == null ? "" : answer.apply(build);
    }

    private Map<String, Function<ArchivedBuild, String>> built() {
        Map<String, Function<ArchivedBuild, String>> map = new LinkedHashMap<>();
        map.put("hall_contest", ArchivedBuild::contestName);
        map.put("hall_contest_id", ArchivedBuild::contest);
        map.put("hall_place", build -> String.valueOf(build.place()));
        map.put("hall_winner", build -> build.namedBy(names));
        map.put(
                "hall_builders",
                build -> build.builders().stream().map(names).sorted().collect(Collectors.joining(BUILDER_SEPARATOR)));
        map.put("hall_score", build -> String.format(Locale.ROOT, "%.2f", build.score()));
        map.put("hall_plot", build -> build.plot().toString());
        map.put("hall_world", build -> build.plot().world());
        map.put(
                "hall_age_days",
                build -> String.valueOf(
                        Duration.between(build.archivedAt(), clock.instant()).toDays()));
        // The day it closed, in this server's zone. "Days ago 0" read as nothing on the day a contest closed.
        map.put(
                "hall_date",
                build -> java.time.format.DateTimeFormatter.ISO_LOCAL_DATE.format(
                        build.archivedAt().atZone(clock.getZone())));
        // Whether the ground it was built on is still a claimed plot. Empty rather than a no, because a
        // window decides what to draw in its place and only it knows the reader's language. This is the one
        // name here that is about today rather than about the day it was won.
        map.put("hall_plot_held", build -> plots.find(build.plot()).isPresent() ? "true" : "");
        // Kept in the order it was written rather than copied into an immutable map, because Map.copyOf
        // salts its walk order per run and this list is what a window and a set of docs are read in.
        return Collections.unmodifiableMap(map);
    }
}
