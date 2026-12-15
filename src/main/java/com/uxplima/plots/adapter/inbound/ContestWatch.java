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

@NullMarked
public final class ContestWatch {

    private final Supplier<Iterable<ContestSpec>> contests;
    private final ContestEntryRepository entries;
    private final Announcements announcements;

    private final Function<String, ContestEffects> fanfares;

    private final Effects effects;
    private final Scheduler scheduler;
    private final Server server;
    private final Clock clock;
    private final org.slf4j.Logger logger;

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

    public void sweep() {
        boolean seeding = lastSeen.isEmpty();
        Instant now = clock.instant();
        for (ContestSpec contest : contests.get()) {
            ContestPhase phase = contest.phaseAt(now);
            ContestPhase before = lastSeen.put(contest.id(), phase);
            if (seeding || phase == before) {
                continue;
            }
            step(contest, "announce", () -> announce(contest, phase, now));
            step(contest, "fanfare", () -> play(contest, phase, now));
        }
    }

    private void step(ContestSpec contest, String what, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException failed) {
            logger.warn("event=contest_watch_step_failed contest={} step={}", contest.id(), what, failed);
        }
    }

    public int watching() {
        return lastSeen.size();
    }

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
            default -> {}
        }
    }
}
