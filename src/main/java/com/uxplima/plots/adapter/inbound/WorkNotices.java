package com.uxplima.plots.adapter.inbound;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class WorkNotices {

    private final PlotRepository plots;
    private final Server server;
    private final Messages messages;
    private final Effects effects;
    private final Scheduler scheduler;
    private final Supplier<List<String>> onHeld;
    private final Clock clock;

    private final Map<PlotId, Instant> told = new ConcurrentHashMap<>();

    static final Duration QUIET = Duration.ofMinutes(1);

    public WorkNotices(
            PlotRepository plots,
            Server server,
            Messages messages,
            Effects effects,
            Scheduler scheduler,
            Supplier<List<String>> onHeld) {
        this(plots, server, messages, effects, scheduler, onHeld, Clock.systemUTC());
    }

    public WorkNotices(
            PlotRepository plots,
            Server server,
            Messages messages,
            Effects effects,
            Scheduler scheduler,
            Supplier<List<String>> onHeld,
            Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.server = Objects.requireNonNull(server, "server");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.onHeld = Objects.requireNonNull(onHeld, "onHeld");
    }

    public void held(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        if (!firstInAWhile(plot)) {
            return;
        }
        scheduler.global(() -> {
            Plot claimed = plots.find(plot).orElse(null);
            if (claimed == null) {
                return;
            }
            for (Player online : server.getOnlinePlayers()) {
                if (claimed.isOwner(online.getUniqueId())) {
                    tell(online, plot);
                }
            }
        });
    }

    private boolean firstInAWhile(PlotId plot) {
        Instant now = clock.instant();
        told.values().removeIf(when -> !when.plus(QUIET).isAfter(now));
        return told.putIfAbsent(plot, now) == null;
    }

    private void tell(Player owner, PlotId plot) {
        if (!effects.run(owner, onHeld.get())) {
            messages.send(owner, Keys.PLOT_WORK_HELD, Text.placeholder("plot", plot.toString()));
        }
    }
}
