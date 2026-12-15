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

@NullMarked
public final class HallWords {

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

    public List<String> names() {
        return List.copyOf(answers.keySet());
    }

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
        map.put(
                "hall_date",
                build -> java.time.format.DateTimeFormatter.ISO_LOCAL_DATE.format(
                        build.archivedAt().atZone(clock.getZone())));
        map.put("hall_plot_held", build -> plots.find(build.plot()).isPresent() ? "true" : "");
        return Collections.unmodifiableMap(map);
    }
}
