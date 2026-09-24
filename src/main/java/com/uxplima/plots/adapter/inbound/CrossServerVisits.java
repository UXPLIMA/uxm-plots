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

/**
 * Sending somebody to a plot that is on another server.
 *
 * <p>The world tells you where to go. A plot world lives on exactly one server, so a plot this server
 * cannot find is a plot somewhere that can, and the estate's own table says where.
 *
 * <p><b>The note is written before the transfer and never after.</b> A proxy moves a player in
 * milliseconds; a note written afterwards is a note for a transfer that has already happened, and the
 * player lands on a lobby with nothing waiting for them and no idea why.
 *
 * <p><b>Nobody is sent to a server that has not said it has the world.</b> Sending them anyway would put
 * them somewhere they did not ask to be, with a note that cannot be used, which is worse than being told
 * the plot cannot be reached.
 *
 * <p>The proxy is spoken to through the channel every proxy understands. Nothing here needs Velocity on
 * the classpath, and a server with no proxy simply never finds a world somewhere else.
 */
@NullMarked
public final class CrossServerVisits {

    /**
     * The channel a proxy listens on, by the name the proxy registers it under.
     *
     * <p>A server sends a plugin message only on a channel the player's connection has registered, and drops any other
     * without a word. Behind Velocity a player's connection registers {@code BungeeCord}, and this sent on
     * {@code bungeecord:main}: the visit said it was taking the player to the other server and nobody moved. Found
     * through a proxy on a scratch network, with a probe listing the channels the player listened on.
     */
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

    /**
     * Send somebody to the server that has this plot's world.
     *
     * <p>Called from the async lane, because it reads the estate.
     *
     * @return whether anybody was sent, so the caller can say the plot is nowhere when nobody was
     */
    public boolean send(Player traveller, PlotId plot) {
        Objects.requireNonNull(traveller, "traveller");
        Objects.requireNonNull(plot, "plot");

        Optional<String> server = estate.whoHas(plot.world());
        if (server.isEmpty()) {
            return false;
        }
        // The note first. A proxy moves a player in milliseconds and a note written afterwards is a note
        // for a transfer that has already happened.
        estate.onTheirWay(new Handoff(traveller.getUniqueId(), plot, clock.instant()));
        messages.send(traveller, Keys.PLOT_VISIT_ACROSS, Text.placeholder("server", server.get()));
        // Sending a plugin message is talking to the player's own connection, so it belongs on the
        // region ticking them.
        scheduler.entity(traveller, () -> connect(traveller, server.get()));
        return true;
    }

    /**
     * Put somebody on the plot they were sent here for, if that is why they are here.
     *
     * <p>Called when a player joins, on the async lane, because it reads the estate. Somebody with no
     * note is somebody who just logged in, which is almost everybody.
     */
    public void arrived(Player traveller, java.util.function.BiConsumer<Player, PlotId> takeThemThere) {
        arrived(traveller, world -> true, takeThemThere);
    }

    /**
     * The same, following a note only on the server that holds the plot's world.
     *
     * <p>A note found anywhere else is a transfer that did not happen: somebody sent from the hub who came back to the
     * hub. It was followed there, which sent them off again with "taking you to the other server" on a login they
     * made to stay. Taken and dropped instead.
     */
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
        // Taken and deleted whichever way this goes. A note that is too old is a transfer that failed, a
        // proxy that refused, or somebody who closed the game on the way, and putting them on a plot a
        // week later would be a teleport nobody can explain.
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

    /** Ask the proxy to move them. */
    private void connect(Player traveller, String server) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeUTF("Connect");
            out.writeUTF(server);
        } catch (IOException impossible) {
            // Writing two strings into memory. Reported rather than swallowed, because an empty catch is
            // the one thing this repository will not have.
            logger.warn("event=connect_unwritable server={}", server, impossible);
            return;
        }
        traveller.sendPluginMessage(plugin, CHANNEL, bytes.toByteArray());
    }

    /** The channel a proxy listens on, which the composition root has to register. */
    public static String channel() {
        return CHANNEL;
    }
}
