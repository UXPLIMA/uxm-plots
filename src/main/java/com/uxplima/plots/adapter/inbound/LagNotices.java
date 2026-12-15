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

@NullMarked
public final class LagNotices {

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

    private void tellTheOwner(Player owner, PlotId plot) {
        if (!effects.run(owner, onPaused.get())) {
            messages.send(owner, Keys.PLOT_REDSTONE_PAUSED, Text.placeholder("plot", plot.toString()));
        }
    }
}
