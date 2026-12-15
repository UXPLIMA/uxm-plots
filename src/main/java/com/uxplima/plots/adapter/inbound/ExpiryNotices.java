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

@NullMarked
public final class ExpiryNotices implements Listener {

    private final InactivePlots inactive;
    private final Server server;
    private final Messages messages;
    private final Supplier<Dormancy> rules;
    private final Scheduler scheduler;
    private final Clock clock;

    private final Map<UUID, Instant> told = new ConcurrentHashMap<>();

    private final Map<UUID, Instant> seenBefore = new ConcurrentHashMap<>();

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

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player arriving = event.getPlayer();
        scheduler.async(() -> arrived(arriving));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPreLogin(org.bukkit.event.player.AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() == org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            remember(event.getUniqueId());
        }
    }

    void remember(UUID player) {
        seenBefore.put(player, lastSeen.apply(player));
    }

    void arrived(Player player) {
        Instant before = seenBefore.remove(player.getUniqueId());
        tell(
                player,
                before == null
                        ? inactive.waitingFor(player.getUniqueId())
                        : inactive.waitingFor(player.getUniqueId(), before));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        told.remove(event.getPlayer().getUniqueId());
    }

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

    public int watching() {
        return told.size();
    }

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

    static long markedIn(List<InactivePlots.Dormant> waiting) {
        return waiting.stream()
                .filter(dormant -> dormant.state() == Dormancy.State.EXPIRED)
                .count();
    }

    static boolean dueAgain(@org.jspecify.annotations.Nullable Instant last, Duration every, Instant now) {
        return last == null || !now.isBefore(last.plus(every));
    }

    static long daysLeft(List<InactivePlots.Dormant> waiting, Dormancy current, Instant now) {
        long shortest = Long.MAX_VALUE;
        for (InactivePlots.Dormant dormant : waiting) {
            Duration left = Duration.between(now, dormant.lastSeen().plus(current.expireAfter()));
            shortest = Math.min(shortest, left.toDays());
        }
        return Math.max(1L, shortest);
    }
}
