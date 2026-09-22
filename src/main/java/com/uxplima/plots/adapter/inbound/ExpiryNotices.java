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
 * <p><b>In game and at their next login.</b> Both halves matter and they are different people. The owner
 * who has just come back after two months hears what their time away did before they do anything else. An
 * owner who is online is active, so the in game half cannot be about their own plots: it is about the people
 * trusted on somebody else's, who are online while the owner is not and stand to lose what they built. They
 * hear it again on the schedule the operator sets.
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

    /**
     * When somebody logging in was last here before, read before the server calls them online.
     *
     * <p><b>The login warning never fired.</b> The server answers anybody online as seen this instant, and
     * the join is after they are online: every plot of theirs read as active, so a player back after three
     * months to plots on the staff's list heard nothing. Read at the pre login, where they are not online
     * yet, and handed to the join.
     */
    private final Map<UUID, Instant> seenBefore = new ConcurrentHashMap<>();

    /** When a player was last on the server, as the server keeps it. */
    private final java.util.function.Function<UUID, Instant> lastSeen;

    public ExpiryNotices(
            InactivePlots inactive,
            Server server,
            Messages messages,
            Supplier<Dormancy> rules,
            Scheduler scheduler,
            Clock clock,
            java.util.function.Function<UUID, Instant> lastSeen) {
        this.lastSeen = Objects.requireNonNull(lastSeen, "lastSeen");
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
        scheduler.async(() -> arrived(arriving));
    }

    /** Read when they were last here, while they are still not online. Runs on the login thread. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPreLogin(org.bukkit.event.player.AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() == org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            remember(event.getUniqueId());
        }
    }

    /** Keep when this player was last here, before logging in makes it now. */
    void remember(UUID player) {
        seenBefore.put(player, lastSeen.apply(player));
    }

    /** Tell somebody who has just arrived what their time away did, as it stood before they came back. */
    void arrived(Player player) {
        Instant before = seenBefore.remove(player.getUniqueId());
        tell(
                player,
                before == null
                        ? inactive.waitingFor(player.getUniqueId())
                        : inactive.waitingFor(player.getUniqueId(), before));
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
                scheduler.async(
                        () -> due.forEach(online -> tellMember(online, inactive.buildingOn(online.getUniqueId()))));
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
    private void tell(Player player, List<InactivePlots.Dormant> waiting) {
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

    /**
     * Somebody trusted on plots whose owners are away, if there are any.
     *
     * <p>This used to ask about the player's own plots, and an online owner is active, so it asked a question
     * whose answer was always nothing: the sweep ran every day on every server and never said a word.
     */
    private void tellMember(Player member, List<InactivePlots.Dormant> building) {
        if (building.isEmpty()) {
            told.remove(member.getUniqueId());
            return;
        }
        told.put(member.getUniqueId(), clock.instant());
        long marked = markedIn(building);
        if (marked > 0) {
            messages.send(member, Keys.PLOT_EXPIRY_MEMBER_MARKED, Text.placeholder("count", String.valueOf(marked)));
            return;
        }
        messages.send(
                member,
                Keys.PLOT_EXPIRY_MEMBER_WARNING,
                Text.placeholder("days", String.valueOf(daysLeft(building, rules.get(), clock.instant()))),
                Text.placeholder("count", String.valueOf(building.size())));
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
