package com.uxplima.plots.adapter.inbound.listener;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import io.papermc.paper.event.player.AsyncChatEvent;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.adapter.inbound.PlotChat;
import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.Standing;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * A channel for the people standing in one plot.
 *
 * <p>Everything it needs is a map. Who is where comes from the presence tracker, whether the plot allows a
 * channel comes from the flags, and both are held in memory: a chat event arrives on a thread that owns no
 * region, so a listener that asked the server where somebody was would throw on Folia.
 *
 * <p>The line is drawn for each listener in their own language rather than rendered once. A channel is a
 * handful of people and the alternative is everybody reading the plugin's own words in whichever language
 * the console happens to be set to.
 *
 * <p>What a player wrote goes in as a placeholder and never as text. Somebody who typed {@code <red>} sees
 * those characters: they do not repaint the line, and they certainly do not get a click that runs a command.
 */
public final class PlotChatListener implements Listener {

    private final PlotChat chat;
    private final Standing standing;
    private final PlotFlagLookup flags;
    private final Messages messages;
    private final Server server;

    public PlotChatListener(PlotChat chat, Standing standing, PlotFlagLookup flags, Messages messages, Server server) {
        this.chat = Objects.requireNonNull(chat, "chat");
        this.standing = Objects.requireNonNull(standing, "standing");
        this.flags = Objects.requireNonNull(flags, "flags");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.server = Objects.requireNonNull(server, "server");
    }

    /**
     * Take a line out of the server's chat and give it to a plot.
     *
     * <p>{@code LOW} and not cancelled already, so a plugin that has muted somebody has muted them here
     * too: a mute that every other channel obeyed and this one did not would be the first thing anybody
     * found.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player speaker = event.getPlayer();
        Optional<PlotId> plot = chat.plotOf(speaker.getUniqueId(), standing);
        if (plot.isEmpty()) {
            return;
        }
        if (!flags.isOn(plot.get(), PlotFlag.CHAT)) {
            // The owner has closed the channel. The line goes to the server as usual rather than nowhere,
            // because a message that vanished would read as the server having eaten it. Said once and not
            // once a line: somebody who has been told knows, and a warning per message is the plugin
            // shouting over the conversation it just refused to carry.
            if (chat.tellOnceThatItIsClosed(speaker.getUniqueId(), plot.get())) {
                messages.send(speaker, Keys.PLOT_CHAT_CLOSED);
            }
            return;
        }
        event.setCancelled(true);
        chat.heardIn(speaker.getUniqueId());
        String said = PlainTextComponentSerializer.plainText().serialize(event.message());
        say(speaker, plot.get(), said);
    }

    /** Let go of what was remembered about a player who has left. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        chat.forget(event.getPlayer().getUniqueId());
    }

    /**
     * Send the line to everybody in the plot, and to whoever is reading every channel.
     *
     * <p>Staff read a different line from the people in the plot, and they should: somebody watching six
     * channels needs to know which one they are looking at, and somebody standing in a plot does not.
     */
    private void say(Player speaker, PlotId plot, String said) {
        Set<UUID> here = chat.everybodyIn(plot, standing);
        for (Player listener : server.getOnlinePlayers()) {
            boolean inside = here.contains(listener.getUniqueId());
            boolean watching = !inside && listener.hasPermission(PlotChat.SPY);
            if (!inside && !watching) {
                continue;
            }
            messages.send(
                    listener,
                    watching ? Keys.PLOT_CHAT_WATCHED : Keys.PLOT_CHAT_LINE,
                    Text.placeholder("player", speaker.getName()),
                    Text.placeholder("plot", plot.toString()),
                    Text.placeholder("message", said));
        }
    }
}
