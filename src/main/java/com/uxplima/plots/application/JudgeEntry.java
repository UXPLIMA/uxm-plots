package com.uxplima.plots.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.application.port.ContestVoteRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestScore;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.ContestVote;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class JudgeEntry {

    @FunctionalInterface
    public interface Dwell {
        Duration of(UUID player, PlotId plot);
    }

    @NullMarked
    public sealed interface Outcome {

        record Judged(ContestEntry entry, ContestScore score, boolean changed) implements Outcome {}

        record NoSuchEntry(PlotId plot) implements Outcome {}

        record NotJudging(ContestPhase phase) implements Outcome {}

        record TheirOwn(ContestEntry entry) implements Outcome {}

        record LookLonger(Duration needed, Duration stood) implements Outcome {}

        record WrongCategories(List<String> wanted) implements Outcome {}

        record NotAJudge() implements Outcome {}

        record OnlyAJuryVotes() implements Outcome {}
    }

    private final ContestEntryRepository entries;
    private final ContestVoteRepository votes;
    private final Dwell dwell;
    private final BiFunction<UUID, ContestSpec, Boolean> isJudge;
    private final Clock clock;

    private final PlotRepository plots;

    public JudgeEntry(
            ContestEntryRepository entries,
            ContestVoteRepository votes,
            Dwell dwell,
            BiFunction<UUID, ContestSpec, Boolean> isJudge,
            Clock clock,
            PlotRepository plots) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.entries = Objects.requireNonNull(entries, "entries");
        this.votes = Objects.requireNonNull(votes, "votes");
        this.dwell = Objects.requireNonNull(dwell, "dwell");
        this.isJudge = Objects.requireNonNull(isJudge, "isJudge");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Outcome judge(UUID voter, ContestSpec contest, PlotId plot, Map<String, Stars> scores) {
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(scores, "scores");

        Instant now = clock.instant();
        ContestPhase phase = contest.phaseAt(now);
        if (phase != ContestPhase.JUDGING) {
            return new Outcome.NotJudging(phase);
        }
        Optional<ContestEntry> held = entries.entryOn(plot);
        if (held.isEmpty() || !held.get().contest().equals(contest.id())) {
            return new Outcome.NoSuchEntry(plot);
        }
        ContestEntry entry = held.get();
        if (entry.isBuiltBy(voter) || buildsOn(voter, plot)) {
            return new Outcome.TheirOwn(entry);
        }
        boolean judge = judges(voter, contest);
        if (!judge && !contest.judging().publicVotes()) {
            return new Outcome.OnlyAJuryVotes();
        }
        Optional<Outcome> wrong = checkCategories(contest, scores, judge);
        if (wrong.isPresent()) {
            return wrong.get();
        }
        Duration needed = contest.judging().mustHaveStoodFor();
        Duration stood = dwell.of(voter, plot);
        if (stood.compareTo(needed) < 0) {
            return new Outcome.LookLonger(needed, stood);
        }
        boolean changed = votes.by(contest.id(), plot, voter).isPresent();
        votes.save(new ContestVote(contest.id(), plot, voter, scores, now, judge));
        return new Outcome.Judged(entry, scoreOf(contest, plot), changed);
    }

    public Optional<ContestVote> voteOf(ContestSpec contest, PlotId plot, UUID voter) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(voter, "voter");
        return votes.by(contest.id(), plot, voter);
    }

    public ContestScore scoreOf(ContestSpec contest, PlotId plot) {
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        return ContestScore.of(votes.on(contest.id(), plot));
    }

    public Optional<ContestEntry> nextToJudge(UUID voter, ContestSpec contest) {
        return toJudge(voter, contest).stream().findFirst();
    }

    public List<ContestEntry> toJudge(UUID voter, ContestSpec contest) {
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(contest, "contest");
        List<PlotId> judged = votes.judgedBy(contest.id(), voter);
        return entries.of(contest.id()).stream()
                .filter(entry ->
                        !entry.isBuiltBy(voter) && !buildsOn(voter, entry.plot()) && !judged.contains(entry.plot()))
                .toList();
    }

    private boolean buildsOn(UUID voter, PlotId plot) {
        return plots.find(plot)
                .map(held -> held.isOwner(voter) || held.isMember(voter))
                .orElse(false);
    }

    public List<Scored> standing(ContestSpec contest) {
        Objects.requireNonNull(contest, "contest");
        List<Scored> all = new ArrayList<>();
        for (ContestEntry entry : entries.of(contest.id())) {
            all.add(new Scored(entry, scoreOf(contest, entry.plot())));
        }
        all.sort((left, right) -> {
            int byScore = Double.compare(
                    right.score().rankedBy(contest.judging()), left.score().rankedBy(contest.judging()));
            if (byScore != 0) {
                return byScore;
            }
            return left.entry().enteredAt().compareTo(right.entry().enteredAt());
        });
        return List.copyOf(all);
    }

    public record Scored(ContestEntry entry, ContestScore score) {

        public Scored {
            Objects.requireNonNull(entry, "entry");
            Objects.requireNonNull(score, "score");
        }
    }

    public List<String> scoredBy(UUID voter, ContestSpec contest) {
        Objects.requireNonNull(voter, "voter");
        Objects.requireNonNull(contest, "contest");
        List<String> categories = contest.judging().categories();
        return judges(voter, contest) && !categories.isEmpty() ? List.copyOf(categories) : List.of(ContestVote.OVERALL);
    }

    private boolean judges(UUID voter, ContestSpec contest) {
        return Boolean.TRUE.equals(isJudge.apply(voter, contest))
                && contest.judging().juryVotes();
    }

    private Optional<Outcome> checkCategories(ContestSpec contest, Map<String, Stars> scores, boolean judge) {
        List<String> categories = contest.judging().categories();
        if (judge && !categories.isEmpty()) {
            Map<String, Stars> wanted = new LinkedHashMap<>(scores);
            wanted.keySet().retainAll(categories);
            if (wanted.size() != categories.size() || scores.size() != categories.size()) {
                return Optional.of(new Outcome.WrongCategories(categories));
            }
            return Optional.empty();
        }
        if (scores.size() != 1 || !scores.containsKey(ContestVote.OVERALL)) {
            return Optional.of(judge ? new Outcome.WrongCategories(categories) : new Outcome.NotAJudge());
        }
        return Optional.empty();
    }
}
