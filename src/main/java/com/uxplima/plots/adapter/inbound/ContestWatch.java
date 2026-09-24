package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.Announcements;
import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.adapter.outbound.contest.ContestEffects;
import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.notice.Announcement;
import com.uxplima.uxmlib.scheduler.Scheduler;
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

    /** What each contest does to the server when it moves on, read out of its own file. */
    private final Function<String, ContestEffects> fanfares;

    private final Effects effects;
    private final Scheduler scheduler;
    private final Server server;
    private final Clock clock;
    private final org.slf4j.Logger logger;

    /** What each contest was in last time. Seeded silently, so a restart announces nothing. */
    private final Map<String, ContestPhase> lastSeen = new HashMap<>();

    public ContestWatch(
            Supplier<Iterable<ContestSpec>> contests,
            ContestEntryRepository entries,
            Announcements announcements,
            Function<String, ContestEffects> fanfares,
            Effects effects,
            Scheduler scheduler,
            Server server,
            Clock clock,
            org.slf4j.Logger logger) {
        this.logger = Objects.requireNonNull(logger, "logger");
        this.contests = Objects.requireNonNull(contests, "contests");
        this.entries = Objects.requireNonNull(entries, "entries");
        this.announcements = Objects.requireNonNull(announcements, "announcements");
        this.fanfares = Objects.requireNonNull(fanfares, "fanfares");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.server = Objects.requireNonNull(server, "server");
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
            // Each on its own. The phase is already marked as seen, so a moment this pass does not reach is a
            // moment nobody hears: a webhook that threw lost the fanfare for good, and every contest after it
            // waited a pass.
            step(contest, "announce", () -> announce(contest, phase, now));
            step(contest, "fanfare", () -> play(contest, phase, now));
        }
    }

    /** Run one part of noticing a contest moved on, and say in the console when it failed. */
    private void step(ContestSpec contest, String what, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException failed) {
            logger.warn("event=contest_watch_step_failed contest={} step={}", contest.id(), what, failed);
        }
    }

    /** How many contests are being watched, which the doctor reports. */
    public int watching() {
        return lastSeen.size();
    }

    /**
     * Run this contest's own effect list for everybody on the server.
     *
     * <p>Requirement forty eight: the lists are the contest's, not the plugin's. Two contests on one
     * server are two events, and an operator who wants a horn for the monthly build off and a single line
     * for the quiet weekly one writes that in each file.
     *
     * <p>Every phase is offered, including the two the Discord line does not carry. Which moments are
     * worth a fanfare is the operator's call, and an empty list is how they say none.
     */
    private void play(ContestSpec contest, ContestPhase phase, Instant now) {
        java.util.List<String> lines = fanfares.apply(contest.id()).on(phase);
        if (lines.isEmpty()) {
            return;
        }
        Map<String, String> words = Map.of(
                "contest", contest.name(),
                "theme", contest.themeAt(now),
                "phase", phase.id(),
                "entries", String.valueOf(entries.of(contest.id()).size()));
        // The sweep is on the async lane and the roster belongs to the global region, which maintains
        // it: a player joining is written there. So the hop is one line, and everything a list does to a
        // player happens on a thread that is allowed to ask.
        scheduler.global(() -> {
            for (Player everybody : server.getOnlinePlayers()) {
                effects.run(everybody, lines, words);
            }
        });
    }

    private void announce(ContestSpec contest, ContestPhase phase, Instant now) {
        switch (phase) {
            case BUILDING ->
                announcements.say(
                        Announcement.CONTEST_ANNOUNCED,
                        Map.of(
                                "contest", contest.name(),
                                "theme", contest.themeAt(now),
                                "opens", Announcements.when(contest.schedule().buildingFrom()),
                                "closes", Announcements.when(contest.schedule().lockedFrom())));
            case JUDGING ->
                announcements.say(
                        Announcement.JUDGING_OPENED,
                        Map.of(
                                "contest", contest.name(),
                                "entries",
                                        String.valueOf(entries.of(contest.id()).size()),
                                "closes", Announcements.when(contest.schedule().closedFrom())));
            // A contest closing is announced by whatever settles it, because that is the pass that knows
            // who won. Announced and locked are moments nobody asked to hear about.
            default -> {
                // Nothing to say.
            }
        }
    }
}
