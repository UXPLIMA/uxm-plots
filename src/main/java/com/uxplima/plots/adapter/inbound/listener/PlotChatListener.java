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

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player speaker = event.getPlayer();
        Optional<PlotId> plot = chat.plotOf(speaker.getUniqueId(), standing);
        if (plot.isEmpty()) {
            return;
        }
        if (!flags.isOn(plot.get(), PlotFlag.CHAT)) {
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

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        chat.forget(event.getPlayer().getUniqueId());
    }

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
