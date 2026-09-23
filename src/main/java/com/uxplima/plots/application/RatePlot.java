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

/**
 * Saying what you think of somebody's build.
 *
 * <p>Five refusals, and every one of them is a way the market's version is gamed. The owner cannot rate
 * their own plot. Somebody trusted on it cannot either, because a build's own crew is not an audience. A
 * player who has not stood in it for long enough cannot, which is the one that stops a friend rating ten
 * plots from a spawn point. Changing a vote has a wait, so nobody sits on a plot moving a rating up and
 * down. And a plot nobody owns has nothing to rate.
 *
 * <p>The dwell time is asked of the caller rather than measured here, because how long somebody has stood
 * somewhere is a question about a server and this is a rule.
 *
 * <p><b>The wait is on changing a vote and not on giving one.</b> Requirement thirty six asks for the
 * wait and requirement thirty nine lets the operator ask for a vote in parts, and the two met here: a
 * voter who scored the build was refused the detail until the wait had passed, so on the shipped hour a
 * complete vote on a three part server took two hours to give. Scoring a part nobody has scored is the
 * same opinion still being given.
 */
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

    /**
     * The two numbers an operator sets, and the parts they ask a vote to be given in.
     *
     * <p>No category is named here or anywhere else in this plugin. Build, detail and theme are what the
     * brief offers as examples and they are examples: what a server rates a build on is a judgement about
     * that server, and a plugin that shipped three of them would have made it.
     *
     * @param categories what a vote is given in, in the order every window draws them, or empty for one
     *     number
     */
    @NullMarked
    public record Rules(Duration mustHaveStoodFor, Duration waitBeforeChanging, List<String> categories) {

        public Rules {
            Objects.requireNonNull(mustHaveStoodFor, "mustHaveStoodFor");
            Objects.requireNonNull(waitBeforeChanging, "waitBeforeChanging");
            categories = List.copyOf(Objects.requireNonNull(categories, "categories"));
        }

        /** Whether this server asks for a vote in parts at all. */
        public boolean inParts() {
            return !categories.isEmpty();
        }
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** It counted. */
        record Rated(Plot plot, Rating rating, boolean changed) implements Outcome {}

        /** Nobody owns this plot, so there is nothing of anybody's to judge. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** It is theirs. */
        record YourOwn(Plot plot) implements Outcome {}

        /** They build here, so they are not an audience. */
        record YouBuildHere(Plot plot) implements Outcome {}

        /** They have not looked at it for long enough. */
        record StayLonger(Plot plot, Duration needed, Duration stood) implements Outcome {}

        /** They rated it lately and may not change it yet. */
        record WaitToChange(Plot plot, Duration left) implements Outcome {}

        /** They named a part this server does not ask for. */
        record NoSuchCategory(Plot plot, String named, List<String> asked) implements Outcome {}
    }

    /**
     * Rate {@code id} at {@code stars}, in one part or in all of them.
     *
     * <p>A server that asks for no parts takes the number as the whole vote. A server that asks for parts
     * and is given no part takes the number as every part at once, which is what somebody who just wants
     * to say five means; naming one part changes that part and leaves the rest of their vote alone.
     *
     * @param category the part they are scoring, or blank for the whole vote
     */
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
        // The build, from here on, and not the square they stand on. A merged build answers every square
        // with its root, and a vote kept by square let one voter rate one build once per square, split its
        // average across them, and read the time they had stood in it off a square nobody notes.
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
            // Refused rather than written, and asked before the wait, because a voter who mistyped a part
            // wants to be told they mistyped it. Told to come back in an hour, they come back in an hour
            // and mistype it again.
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

    /**
     * Whether this would change something they have already said, rather than finish saying it.
     *
     * <p>The wait is on changing a vote. Scoring a part they have not scored is not changing anything: it
     * is the same opinion, still being given. Asking both questions with one {@code find} treated them as
     * the same thing, and on a server that named three parts with the shipped hour long wait, giving one
     * complete vote took two hours. The voter scored the build, was told to come back in an hour to score
     * the detail, and did not.
     *
     * <p>That is the whole of what categories are for, so the bug was not the wait being too long. It was
     * that requirement thirty six's wait had been read as covering requirement thirty nine's parts, and
     * nobody would find it on the shipped file, which names no parts at all.
     *
     * <p>A number given with no part named is a change whatever they said before, because it writes every
     * part at once.
     */
    private static boolean wouldChangeWhatTheySaid(Rating before, String category) {
        return category.isBlank() || before.byCategory().containsKey(category);
    }

    /**
     * The vote as it will be written.
     *
     * <p>One opinion, however many parts it has. A part they have scored before is replaced and the rest
     * of what they said stands, because changing your mind about the detail of a build is not changing
     * your mind about the build.
     */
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
        // No part named on a server that asks for parts: they said one number about the whole build, so
        // every part gets it.
        Map<String, Stars> all = new LinkedHashMap<>();
        for (String part : rules.categories()) {
            all.put(part, stars);
        }
        return Rating.scored(id, voter, all, clock.instant());
    }
}
