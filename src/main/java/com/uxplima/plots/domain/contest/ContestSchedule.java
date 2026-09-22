package com.uxplima.plots.domain.contest;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * When a contest does each of its five things.
 *
 * <p>Held as a start and three lengths rather than as five timestamps. An operator writing a contest
 * thinks "announce it Monday, three days to build, a day's gap, two days of voting", and five absolute
 * times is four chances to write one of them before the one in front of it.
 *
 * <p>The phase is worked out from the clock every time anybody asks and is never stored. That is the whole
 * of requirement 51: a phase that passed while the server was down needs no catching up, because there was
 * never a stored phase to be behind. A contest that was running resumes where it stopped for the same
 * reason. A plugin with a {@code current_phase} column has to write the code that fixes it after a crash,
 * and that code only ever runs on the morning it is needed.
 *
 * @param announcedAt when it is said
 * @param building how long people have to build, starting at the announcement
 * @param locked the gap between building and judging, which may be nothing
 * @param judging how long people have to vote
 * @param repeat whether it comes round again
 */
public record ContestSchedule(
        Instant announcedAt, Duration building, Duration locked, Duration judging, Repeat repeat) {

    public ContestSchedule {
        Objects.requireNonNull(announcedAt, "announcedAt");
        Objects.requireNonNull(building, "building");
        Objects.requireNonNull(locked, "locked");
        Objects.requireNonNull(judging, "judging");
        Objects.requireNonNull(repeat, "repeat");
        if (building.isNegative() || locked.isNegative() || judging.isNegative()) {
            throw new IllegalArgumentException("a contest phase cannot last less than no time at all");
        }
        if (building.isZero()) {
            throw new IllegalArgumentException("a contest with no building time is a contest nobody can enter");
        }
        if (judging.isZero()) {
            throw new IllegalArgumentException("a contest with no judging time is a contest nobody can vote in");
        }
    }

    /** When building opens, which is the announcement. */
    public Instant buildingFrom() {
        return announcedAt;
    }

    /** When building closes and the entries freeze. */
    public Instant lockedFrom() {
        return announcedAt.plus(building);
    }

    /** When voting opens. */
    public Instant judgingFrom() {
        return lockedFrom().plus(locked);
    }

    /** When it is over. */
    public Instant closedFrom() {
        return judgingFrom().plus(judging);
    }

    /** How long one whole run takes. */
    public Duration wholeRun() {
        return building.plus(locked).plus(judging);
    }

    /**
     * Which phase this contest is in at {@code now}.
     *
     * <p>{@code ANNOUNCED} before the start, because a contest written for next Saturday is one the server
     * can already talk about. Everything else follows from the three lengths.
     */
    public ContestPhase phaseAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Instant at = shifted(now);
        if (at.isBefore(announcedAt)) {
            return ContestPhase.ANNOUNCED;
        }
        if (at.isBefore(lockedFrom())) {
            return ContestPhase.BUILDING;
        }
        if (at.isBefore(judgingFrom())) {
            return ContestPhase.LOCKED;
        }
        if (at.isBefore(closedFrom())) {
            return ContestPhase.JUDGING;
        }
        return ContestPhase.CLOSED;
    }

    /**
     * When the phase this contest is in ends, or nothing when it is closed for good.
     *
     * <p>This is what a boss bar counts down, so it has to be the end of the phase somebody is looking at
     * rather than the end of the contest.
     */
    public Optional<Instant> phaseEndsAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Instant at = shifted(now);
        Instant ends =
                switch (phaseAt(now)) {
                    case ANNOUNCED -> announcedAt;
                    case BUILDING -> lockedFrom();
                    case LOCKED -> judgingFrom();
                    case JUDGING -> closedFrom();
                    case CLOSED -> null;
                };
        if (ends == null) {
            return nextRunFrom(now).map(run -> run.announcedAt);
        }
        // Shifted back into the run the caller is actually in, which is the same offset the phase was read
        // at. Handing back a time in run one while the server is in run five would count down a week ago.
        return Optional.of(ends.plus(Duration.between(at, now)));
    }

    /**
     * The same schedule with the phase it is in ending now.
     *
     * <p>Requirement eighty one lets a member of staff end a phase. <b>A phase is not a thing that can be
     * ended.</b> It is read off the clock: which one a contest is in is decided by four numbers and the
     * time of day, and there is nowhere to write "this one is over". Ending one therefore means moving the
     * clock the contest is read against, which is one number and not four.
     *
     * <p>So the whole schedule is shifted back by exactly the time the phase had left. Every boundary moves
     * with it, so the phase ends on the second and the ones after it keep the lengths the operator wrote. A
     * repeating contest keeps repeating on its own beat, moved back by the same amount.
     *
     * <p>The announcement time in the file becomes a time nobody announced anything at, and that is what it
     * always was: the origin the other three numbers are measured from, not a record of when somebody typed
     * it.
     *
     * @return nothing when the contest is closed for good, because there is no phase left to end
     */
    public Optional<ContestSchedule> endingThePhaseNow(Instant now) {
        Objects.requireNonNull(now, "now");
        if (phaseAt(now) == ContestPhase.CLOSED && repeat.every().isEmpty()) {
            return Optional.empty();
        }
        return phaseEndsAt(now)
                .map(ends -> Duration.between(now, ends))
                .filter(left -> !left.isNegative())
                .map(left -> new ContestSchedule(announcedAt.minus(left), building, locked, judging, repeat));
    }

    /**
     * How long until the phase ends, which is never negative.
     *
     * <p>Zero rather than a negative when a contest is closed for good. Nothing counts down from a contest
     * that is over and nothing should look like it is about to.
     */
    public Duration phaseLeftAt(Instant now) {
        return phaseEndsAt(now)
                .map(ends -> Duration.between(now, ends))
                .filter(left -> !left.isNegative())
                .orElse(Duration.ZERO);
    }

    /**
     * How much of the phase somebody is looking at is still to come, from one down to nothing.
     *
     * <p>This is what a boss bar's bar is. Worked out from the clock every time it is asked rather than
     * counted down from a number held somewhere: a held number is wrong after a lag spike, wrong after a
     * restart, and wrong on the one server that runs the tick loop slowly, and none of those are visible
     * to whoever wrote it.
     *
     * <p>Two phases have no length to measure against and they answer opposite ends of the bar.
     *
     * <p>Announced reads as full. Its length is however long the operator left between writing the file and
     * the day they named, which nothing records and no bar could draw. The words beside the bar say when it
     * starts, which is the part anybody wanted.
     *
     * <p>Closed reads as empty. Nothing counts down from a contest that is over and nothing should look
     * like it is about to.
     */
    public double phaseLeftFractionAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Duration span = phaseSpanAt(now).orElse(null);
        if (span == null) {
            return phaseAt(now) == ContestPhase.CLOSED ? 0.0d : 1.0d;
        }
        double left = (double) phaseLeftAt(now).toMillis() / span.toMillis();
        return Math.clamp(left, 0.0d, 1.0d);
    }

    /**
     * How long the phase somebody is looking at lasts from end to end, when it has a written length.
     *
     * <p>Empty for announced and for closed. Neither is a length the file wrote: one is however long the
     * operator waited before the day they named, and the other has no end at all.
     */
    public Optional<Duration> phaseSpanAt(Instant now) {
        Objects.requireNonNull(now, "now");
        return switch (phaseAt(now)) {
            case ANNOUNCED, CLOSED -> Optional.empty();
            case BUILDING -> Optional.of(building);
            case LOCKED -> Optional.of(locked);
            case JUDGING -> Optional.of(judging);
        };
    }

    /**
     * When the run holding {@code now} was announced.
     *
     * <p>Which run it is, said as a moment rather than as a number, because a number means nothing to
     * anything that stores a time. Everything that asks "has this already happened" has to ask it about
     * the run the clock is in: a weekly contest that asked about the contest would be a weekly contest
     * that happened once.
     *
     * <p>Before the first announcement, and for a contest that happens once, it is the announcement
     * itself. There is only ever one run to be in.
     */
    public Instant runStartedAt(Instant now) {
        Objects.requireNonNull(now, "now");
        Optional<Duration> every = repeat.every();
        if (every.isEmpty()) {
            return announcedAt;
        }
        return announcedAt.plus(every.get().multipliedBy(runsBefore(now, every.get())));
    }

    /** The run after the one holding {@code now}, when this contest comes round again. */
    public Optional<ContestSchedule> nextRunFrom(Instant now) {
        Objects.requireNonNull(now, "now");
        return repeat.every().map(every -> {
            long runs = runsBefore(now, every) + 1L;
            return new ContestSchedule(announcedAt.plus(every.multipliedBy(runs)), building, locked, judging, repeat);
        });
    }

    /**
     * The moment {@code now} maps to inside the first run.
     *
     * <p>A repeating contest is one schedule read again and again rather than a list of schedules, so the
     * question "which phase is it in" is answered by folding the clock back into the first run. A contest
     * that has run for a year is the same four numbers it was written with.
     */
    private Instant shifted(Instant now) {
        Optional<Duration> every = repeat.every();
        if (every.isEmpty() || now.isBefore(announcedAt)) {
            return now;
        }
        return now.minus(every.get().multipliedBy(runsBefore(now, every.get())));
    }

    /** How many whole repeats have gone by since the announcement. */
    private long runsBefore(Instant now, Duration every) {
        if (now.isBefore(announcedAt) || every.isZero()) {
            return 0L;
        }
        return Duration.between(announcedAt, now).toSeconds() / every.toSeconds();
    }
}
