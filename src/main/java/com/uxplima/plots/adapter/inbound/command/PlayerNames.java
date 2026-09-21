package com.uxplima.plots.adapter.inbound.command;

import java.util.Objects;
import java.util.UUID;

import org.bukkit.Server;

/**
 * The name behind a player id.
 *
 * <p>A plot stores who owns it as an id, because a name changes and an id does not. Every line a player
 * reads has to turn that back into a name, and the server is the only thing that knows it.
 *
 * <p>A player the server has never seen has no name to give. The id is written out instead, which is ugly
 * and honest: an owner line that said "unknown" would look like a defect in the plugin rather than like a
 * player this server has never met.
 *
 * <p>The lookup can read the player's own file, so this is called from the async lane and never from a
 * region thread.
 */
public final class PlayerNames {

    private final Server server;

    public PlayerNames(Server server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    /** The name, or the id written out when the server has never seen them. */
    public String of(UUID player) {
        Objects.requireNonNull(player, "player");
        String name = server.getOfflinePlayer(player).getName();
        return name == null ? player.toString() : name;
    }
}
