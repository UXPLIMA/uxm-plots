package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import com.uxplima.plots.adapter.outbound.Announcements;
import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.notice.Announcement;
import org.jspecify.annotations.NullMarked;

/**
 * Noticing that a contest has moved on, so a channel can be told.
 *
 * <p>A phase is worked out from the clock, which is the rule this whole plugin runs on and has one cost:
 * there is no moment when one changes and nothing to subscribe to. Something has to look.
 *
 * <p>What it looks at is small: the contests, which is a handful of files. This is the cheapest watch in
 * the plugin and it is here for the same reason the level watch is, in the same shape.
 *
 * <p>What each contest was in is held in memory and seeded on the first pass without telling anybody.
 * A restart therefore announces nothing, which is right: a contest that opened on Tuesday is not news on
 * Thursday, and the alternative is a channel that reposts every running contest every time the server
 * comes back.
 */
@NullMarked
public final class ContestWatch {

    private final Supplier<Iterable<ContestSpec>> contests;
    private final ContestEntryRepository entries;
    private final Announcements announcements;
    private final Clock clock;

    /** What each contest was in last time. Seeded silently, so a restart announces nothing. */
    private final Map<String, ContestPhase> lastSeen = new HashMap<>();

    public ContestWatch(
            Supplier<Iterable<ContestSpec>> contests,
            ContestEntryRepository entries,
            Announcements announcements,
            Clock clock) {
        this.contests = Objects.requireNonNull(contests, "contests");
        this.entries = Objects.requireNonNull(entries, "entries");
        this.announcements = Objects.requireNonNull(announcements, "announcements");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Look at every contest and say which have moved on. Runs on the async lane. */
    public void sweep() {
        boolean seeding = lastSeen.isEmpty();
        Instant now = clock.instant();
        for (ContestSpec contest : contests.get()) {
            ContestPhase phase = contest.phaseAt(now);
            ContestPhase before = lastSeen.put(contest.id(), phase);
            if (seeding || phase == before) {
                continue;
            }
            announce(contest, phase, now);
        }
    }

    /** How many contests are being watched, which the doctor reports. */
    public int watching() {
        return lastSeen.size();
    }

    private void announce(ContestSpec contest, ContestPhase phase, Instant now) {
        switch (phase) {
            case BUILDING ->
                announcements.say(
                        Announcement.CONTEST_ANNOUNCED,
                        Map.of(
                                "contest", contest.name(),
                                "theme", contest.themeAt(now),
                                "opens", contest.schedule().buildingFrom().toString(),
                                "closes", contest.schedule().lockedFrom().toString()));
            case JUDGING ->
                announcements.say(
                        Announcement.JUDGING_OPENED,
                        Map.of(
                                "contest", contest.name(),
                                "entries",
                                        String.valueOf(entries.of(contest.id()).size()),
                                "closes", contest.schedule().closedFrom().toString()));
            // A contest closing is announced by whatever settles it, because that is the pass that knows
            // who won. Announced and locked are moments nobody asked to hear about.
            default -> {
                // Nothing to say.
            }
        }
    }
}
