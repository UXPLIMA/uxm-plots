package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToLongBiFunction;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.RatingRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Rating;
import com.uxplima.plots.domain.Stars;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class RatePlot {

    private final PlotRepository plots;
    private final RatingRepository ratings;
    private final ToLongBiFunction<UUID, PlotId> dwellSeconds;
    private final Clock clock;

    public RatePlot(
            PlotRepository plots, RatingRepository ratings, ToLongBiFunction<UUID, PlotId> dwellSeconds, Clock clock) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.ratings = Objects.requireNonNull(ratings, "ratings");
        this.dwellSeconds = Objects.requireNonNull(dwellSeconds, "dwellSeconds");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @NullMarked
    public record Rules(Duration mustHaveStoodFor, Duration waitBeforeChanging, List<String> categories) {

        public Rules {
            Objects.requireNonNull(mustHaveStoodFor, "mustHaveStoodFor");
            Objects.requireNonNull(waitBeforeChanging, "waitBeforeChanging");
            categories = List.copyOf(Objects.requireNonNull(categories, "categories"));
        }

        public boolean inParts() {
            return !categories.isEmpty();
        }
    }

    @NullMarked
    public sealed interface Outcome {

        record Rated(Plot plot, Rating rating, boolean changed) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record YourOwn(Plot plot) implements Outcome {}

        record YouBuildHere(Plot plot) implements Outcome {}

        record StayLonger(Plot plot, Duration needed, Duration stood) implements Outcome {}

        record WaitToChange(Plot plot, Duration left) implements Outcome {}

        record NoSuchCategory(Plot plot, String named, List<String> asked) implements Outcome {}
    }

    public Outcome run(UUID voter, PlotId id, String category, Stars stars, Rules rules) {
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(stars, "stars");
        Objects.requireNonNull(rules, "rules");

        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return new Outcome.NotClaimed(id);
        }
        Plot plot = held.get();
        PlotId build = plot.id();
        if (plot.isOwner(voter)) {
            return new Outcome.YourOwn(plot);
        }
        if (plot.isMember(voter)) {
            return new Outcome.YouBuildHere(plot);
        }
        Duration stood = Duration.ofSeconds(dwellSeconds.applyAsLong(voter, build));
        if (stood.compareTo(rules.mustHaveStoodFor()) < 0) {
            return new Outcome.StayLonger(plot, rules.mustHaveStoodFor(), stood);
        }
        if (!category.isBlank() && !rules.categories().contains(category)) {
            return new Outcome.NoSuchCategory(plot, category, rules.categories());
        }
        Optional<Rating> before = ratings.find(build, voter);
        if (before.isPresent() && wouldChangeWhatTheySaid(before.get(), category)) {
            Duration since = Duration.between(before.get().when(), clock.instant());
            if (since.compareTo(rules.waitBeforeChanging()) < 0) {
                return new Outcome.WaitToChange(plot, rules.waitBeforeChanging().minus(since));
            }
        }
        Rating rating = written(build, voter, category, stars, rules, before.orElse(null));
        ratings.save(rating);
        return new Outcome.Rated(plot, rating, before.isPresent());
    }

    private static boolean wouldChangeWhatTheySaid(Rating before, String category) {
        return category.isBlank() || before.byCategory().containsKey(category);
    }

    private Rating written(
            PlotId id,
            UUID voter,
            String category,
            Stars stars,
            Rules rules,
            @org.jspecify.annotations.Nullable Rating before) {
        if (!rules.inParts()) {
            return Rating.plain(id, voter, stars, clock.instant());
        }
        if (!category.isBlank()) {
            Rating standing = before != null && !before.byCategory().isEmpty()
                    ? before
                    : Rating.scored(id, voter, Map.of(category, stars), clock.instant());
            return standing.scoring(category, stars, clock.instant());
        }
        Map<String, Stars> all = new LinkedHashMap<>();
        for (String part : rules.categories()) {
            all.put(part, stars);
        }
        return Rating.scored(id, voter, all, clock.instant());
    }
}
