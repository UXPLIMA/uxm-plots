package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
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
 * Telling the owner and the staff that a plot's redstone was switched off.
 *
 * <p>Switching it off is half of what an operator needs. The other half is that somebody knows: a plot
 * that has gone quiet with no explanation is a support ticket, and a lag machine nobody is told about is
 * one that gets rebuilt tomorrow by the same player.
 *
 * <p><b>The staff notice names the plot.</b> A line saying the server is lagging is a line staff can do
 * nothing with; a line naming a plot is a line they can walk to.
 *
 * <p>Called once per pause, from the region the redstone event arrived on, so everything here hops off it
 * at once: reading who owns a plot is a map read but finding who is online is the global region's.
 */
@NullMarked
public final class LagNotices {

    /** Who reads the notice. Off unless a server grants it, like everything else an operator does. */
    public static final String NODE = "uxmplots.admin.lag";

    private final PlotRepository plots;
    private final Server server;
    private final Messages messages;
    private final Effects effects;
    private final Scheduler scheduler;
    private final Supplier<List<String>> onPaused;

    public LagNotices(
            PlotRepository plots,
            Server server,
            Messages messages,
            Effects effects,
            Scheduler scheduler,
            Supplier<List<String>> onPaused) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.server = Objects.requireNonNull(server, "server");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.onPaused = Objects.requireNonNull(onPaused, "onPaused");
    }

    /** Say that this plot's redstone has been switched off. */
    public void paused(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        scheduler.global(() -> {
            Plot claimed = plots.find(plot).orElse(null);
            for (Player online : server.getOnlinePlayers()) {
                if (claimed != null && claimed.isOwner(online.getUniqueId())) {
                    tellTheOwner(online, plot);
                } else if (online.hasPermission(NODE)) {
                    messages.send(online, Keys.PLOT_REDSTONE_STAFF, Text.placeholder("plot", plot.toString()));
                }
            }
        });
    }

    /**
     * What the owner reads.
     *
     * <p>An effect list like every other interaction here, and the shipped line when the operator wrote
     * none. A server that wants a sound and a title on a lag machine writes them; a server that wants the
     * owner told quietly writes one message and nothing else.
     */
    private void tellTheOwner(Player owner, PlotId plot) {
        if (!effects.run(owner, onPaused.get())) {
            messages.send(owner, Keys.PLOT_REDSTONE_PAUSED, Text.placeholder("plot", plot.toString()));
        }
    }
}
