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

/**
 * Telling the owner that their plot's work is waiting for the server.
 *
 * <p>Holding the work is half of what a busy server needs. The other half is that the person who asked
 * knows: somebody who typed a reset, read that it had started, and then watched nothing happen for forty
 * seconds types it again, and the second one queues behind the first. Silence is how a pause becomes two
 * jobs.
 *
 * <p>Once per hold and not once per try. A server under load stays under load for seconds at a time, and a
 * line a second would be this plugin adding to the noise it is holding back to stay out of.
 *
 * <p>And once a minute per plot, not once per hold. The work stops whenever the server dips under the floor
 * and starts again the moment it is back over it, so a server hovering at the floor holds one job several
 * times. The owner who had just claimed a plot read the same line twice for one wall being painted.
 *
 * <p>Called from whichever region was about to run the batch, so it hops to the global region at once:
 * finding who is online is the global region's business.
 */
@NullMarked
public final class WorkNotices {

    private final PlotRepository plots;
    private final Server server;
    private final Messages messages;
    private final Effects effects;
    private final Scheduler scheduler;
    private final Supplier<List<String>> onHeld;
    private final Clock clock;

    /** When each plot's owner was last told, so a hold that flickers is one line and not several. */
    private final Map<PlotId, Instant> told = new ConcurrentHashMap<>();

    /** How long after telling an owner their plot is held nothing more is said about it. */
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

    /**
     * Say that the work on this plot is waiting for the server to catch up.
     *
     * <p>The owner and nobody else. Work on a plot is the owner's business, and an operator watching every
     * held job on a busy server would be reading a line per plot for as long as the server was busy, which
     * is the moment they can least afford to be reading anything.
     */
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

    /** Whether this plot's owner has heard nothing about a hold for a minute, noting that they now have. */
    private boolean firstInAWhile(PlotId plot) {
        Instant now = clock.instant();
        told.values().removeIf(when -> !when.plus(QUIET).isAfter(now));
        return told.putIfAbsent(plot, now) == null;
    }

    /**
     * What the owner reads.
     *
     * <p>An effect list like every other thing a player is told here, and the shipped line when the
     * operator wrote none. A server that wants an action bar while the work waits writes one; a server
     * that wants one quiet message writes nothing and gets it.
     */
    private void tell(Player owner, PlotId plot) {
        if (!effects.run(owner, onHeld.get())) {
            messages.send(owner, Keys.PLOT_WORK_HELD, Text.placeholder("plot", plot.toString()));
        }
    }
}
