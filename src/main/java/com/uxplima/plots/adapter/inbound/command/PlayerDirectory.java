package com.uxplima.plots.adapter.inbound.command;

import java.util.Objects;
import java.util.UUID;

import org.bukkit.Server;

/**
 * The name behind a player id, and the id behind a name.
 *
 * <p>Named a directory rather than names, because uxmLib already has a {@code PlayerNames} and it is the
 * suggestion source a command argument uses. Two classes with one name in one file is how the wrong one
 * gets imported.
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
public final class PlayerDirectory {

    private final Server server;

    public PlayerDirectory(Server server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    /**
     * The id behind a name, or empty when this server has never seen that player.
     *
     * <p>The online players are asked first, because that answer is free and it is the usual case. A name
     * the server has met before is found in its own player data; a name it has never met answers empty
     * rather than being looked up on the internet, because a command that waited on a web service would
     * hold a thread open for every mistyped name.
     */
    public java.util.Optional<UUID> idOf(String name) {
        Objects.requireNonNull(name, "name");
        org.bukkit.entity.Player online = server.getPlayerExact(name);
        if (online != null) {
            return java.util.Optional.of(online.getUniqueId());
        }
        org.bukkit.OfflinePlayer known = server.getOfflinePlayerIfCached(name);
        return known == null ? java.util.Optional.empty() : java.util.Optional.of(known.getUniqueId());
    }

    /**
     * The player, when they are on this server right now.
     *
     * <p>For a line that is meant for them now, such as an invitation. Somebody who is not here reads
     * nothing, and the person who asked is told who they asked either way.
     */
    public java.util.Optional<org.bukkit.entity.Player> online(UUID player) {
        Objects.requireNonNull(player, "player");
        return java.util.Optional.ofNullable(server.getPlayer(player));
    }

    /** The name, or the id written out when the server has never seen them. */
    public String of(UUID player) {
        Objects.requireNonNull(player, "player");
        String name = server.getOfflinePlayer(player).getName();
        return name == null ? player.toString() : name;
    }
}
