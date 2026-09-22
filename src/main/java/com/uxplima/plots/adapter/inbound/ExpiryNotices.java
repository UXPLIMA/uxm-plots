package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import com.uxplima.plots.application.InactivePlots;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.expiry.Dormancy;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Telling somebody their plots are running out of time.
 *
 * <p>Requirement seventy seven, and it had everything but this. The rules were written, the three states
 * were written, {@code waitingFor} was written and tested, and the two lines a player reads were written in
 * both languages. <b>Nothing called any of it.</b> A player came back after three months to plots on the
 * staff's inactive list and had never been told anything at all.
 *
 * <p>It stayed invisible because every piece of it was there. The only thing missing was a caller, and
 * nothing in this plugin looks for those: the guard that would have caught it excused every key whose
 * declaration is long enough to wrap, which these two are.
 *
 * <p><b>In game and at their next login.</b> Both halves matter and they are different people: the one who
 * has just come back after two months needs to hear it before they do anything else, and the one who is on
 * every day while a plot they forgot about ages out needs to hear it again on a schedule the operator sets.
 *
 * <p>Said about the nearest plot rather than about all of them. Somebody who logs in to a list of six
 * warnings closes the chat; one who is told the nearest date does something about it.
 */
@NullMarked
public final class ExpiryNotices implements Listener {

    private final InactivePlots inactive;
    private final Server server;
    private final Messages messages;
    private final Supplier<Dormancy> rules;
    private final Scheduler scheduler;
    private final Clock clock;

    /** When each player was last told, so the schedule is a schedule and not a line a tick. */
    private final Map<UUID, Instant> told = new ConcurrentHashMap<>();

    public ExpiryNotices(
            InactivePlots inactive,
            Server server,
            Messages messages,
            Supplier<Dormancy> rules,
            Scheduler scheduler,
            Clock clock) {
        this.inactive = Objects.requireNonNull(inactive, "inactive");
        this.server = Objects.requireNonNull(server, "server");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Tell somebody who has just arrived, before they do anything else.
     *
     * <p>Reads the plot store, so it hops off the join at once. The line arrives a moment after they land,
     * which is the right moment: a warning sent during the loading screen is a warning nobody reads.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player arriving = event.getPlayer();
        scheduler.async(() -> tell(arriving));
    }

    /** Let go of somebody who has left, so the map is bounded by who is online. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        told.remove(event.getPlayer().getUniqueId());
    }

    /**
     * Tell everybody online who is due to hear it again.
     *
     * <p><b>Two lanes, because the two halves belong to different owners.</b> Who is online is the global
     * region's and asking for it anywhere else throws on Folia; what somebody owns is the plot store's and
     * asking for that on a region holds the server while it answers. So the roster is read there, the
     * store is read here, and the line itself is a packet, which is the one thing a player is happy to be
     * sent from anywhere.
     */
    public void sweep() {
        Duration every = rules.get().tellEvery();
        Instant now = clock.instant();
        scheduler.global(() -> {
            List<Player> due = new java.util.ArrayList<>();
            for (Player online : server.getOnlinePlayers()) {
                if (dueAgain(told.get(online.getUniqueId()), every, now)) {
                    due.add(online);
                }
            }

            if (!due.isEmpty()) {
                scheduler.async(() -> due.forEach(this::tell));
            }
        });
    }

    /** How many players are being kept track of, which the doctor reports. */
    public int watching() {
        return told.size();
    }

    /**
     * One player, if they have anything to hear.
     *
     * <p>Marked beats warned. Somebody with one plot already on the staff's list and another a week off it
     * has one thing to do about the first and time for the second, and a line about the second would read
     * as the whole answer.
     */
    private void tell(Player player) {
        List<InactivePlots.Dormant> waiting = inactive.waitingFor(player.getUniqueId());
        if (waiting.isEmpty()) {
            told.remove(player.getUniqueId());
            return;
        }
        long marked = markedIn(waiting);
        told.put(player.getUniqueId(), clock.instant());
        if (marked > 0) {
            messages.send(player, Keys.PLOT_EXPIRY_MARKED, Text.placeholder("count", String.valueOf(marked)));
            return;
        }
        messages.send(
                player,
                Keys.PLOT_EXPIRY_WARNING,
                Text.placeholder("days", String.valueOf(daysLeft(waiting, rules.get(), clock.instant()))),
                Text.placeholder("count", String.valueOf(waiting.size())));
    }

    /** How many of their plots are already on the staff's list. */
    static long markedIn(List<InactivePlots.Dormant> waiting) {
        return waiting.stream()
                .filter(dormant -> dormant.state() == Dormancy.State.EXPIRED)
                .count();
    }

    /** Whether somebody told at {@code last} is due to hear it again. */
    static boolean dueAgain(@org.jspecify.annotations.Nullable Instant last, Duration every, Instant now) {
        return last == null || !now.isBefore(last.plus(every));
    }

    /**
     * How long the nearest plot has, in whole days, never less than one.
     *
     * <p>Rounded up. Told they have zero days, somebody reads it as already gone and does not bother, which
     * is the opposite of what a warning is for.
     */
    static long daysLeft(List<InactivePlots.Dormant> waiting, Dormancy current, Instant now) {
        long shortest = Long.MAX_VALUE;
        for (InactivePlots.Dormant dormant : waiting) {
            Duration left = Duration.between(now, dormant.lastSeen().plus(current.expireAfter()));
            shortest = Math.min(shortest, left.toDays());
        }
        return Math.max(1L, shortest);
    }
}
