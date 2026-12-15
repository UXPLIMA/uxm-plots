package com.uxplima.plots.adapter.inbound;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.AcrossServers;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.across.Handoff;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
public final class CrossServerVisits {

    private static final String CHANNEL = "BungeeCord";

    private final Plugin plugin;
    private final AcrossServers estate;
    private final Messages messages;
    private final Scheduler scheduler;
    private final Supplier<Duration> within;
    private final Clock clock;
    private final Logger logger;

    public CrossServerVisits(
            Plugin plugin,
            AcrossServers estate,
            Messages messages,
            Scheduler scheduler,
            Supplier<Duration> within,
            Clock clock,
            Logger logger) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.estate = Objects.requireNonNull(estate, "estate");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.within = Objects.requireNonNull(within, "within");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public boolean send(Player traveller, PlotId plot) {
        Objects.requireNonNull(traveller, "traveller");
        Objects.requireNonNull(plot, "plot");

        Optional<String> server = estate.whoHas(plot.world());
        if (server.isEmpty()) {
            return false;
        }
        estate.onTheirWay(new Handoff(traveller.getUniqueId(), plot, clock.instant()));
        messages.send(traveller, Keys.PLOT_VISIT_ACROSS, Text.placeholder("server", server.get()));
        scheduler.entity(traveller, () -> connect(traveller, server.get()));
        return true;
    }

    public void arrived(Player traveller, java.util.function.BiConsumer<Player, PlotId> takeThemThere) {
        arrived(traveller, world -> true, takeThemThere);
    }

    public void arrived(
            Player traveller,
            java.util.function.Predicate<String> worldIsHere,
            java.util.function.BiConsumer<Player, PlotId> takeThemThere) {
        Objects.requireNonNull(traveller, "traveller");
        Objects.requireNonNull(worldIsHere, "worldIsHere");
        Objects.requireNonNull(takeThemThere, "takeThemThere");

        Optional<Handoff> note = estate.arriving(traveller.getUniqueId());
        if (note.isEmpty()) {
            return;
        }
        if (!note.get().stillMeantAt(clock.instant(), within.get())) {
            logger.debug(
                    "event=handoff_stale player={} plot={}",
                    traveller.getName(),
                    note.get().plot());
            return;
        }
        if (!worldIsHere.test(note.get().plot().world())) {
            logger.debug(
                    "event=handoff_elsewhere player={} plot={}",
                    traveller.getName(),
                    note.get().plot());
            return;
        }
        takeThemThere.accept(traveller, note.get().plot());
    }

    private void connect(Player traveller, String server) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeUTF("Connect");
            out.writeUTF(server);
        } catch (IOException impossible) {
            logger.warn("event=connect_unwritable server={}", server, impossible);
            return;
        }
        traveller.sendPluginMessage(plugin, CHANNEL, bytes.toByteArray());
    }

    public static String channel() {
        return CHANNEL;
    }
}
