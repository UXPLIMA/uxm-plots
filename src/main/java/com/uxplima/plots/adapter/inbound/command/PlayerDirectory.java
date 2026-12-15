package com.uxplima.plots.adapter.inbound.command;

import java.util.Objects;
import java.util.UUID;

import org.bukkit.Server;

public final class PlayerDirectory {

    private static final int SHORT_ID = 8;

    private final Server server;

    private final java.util.function.Function<UUID, java.util.Optional<String>> remembered;

    public PlayerDirectory(Server server) {
        this(server, player -> java.util.Optional.empty());
    }

    public PlayerDirectory(Server server, java.util.function.Function<UUID, java.util.Optional<String>> remembered) {
        this.server = Objects.requireNonNull(server, "server");
        this.remembered = Objects.requireNonNull(remembered, "remembered");
    }

    public java.util.Optional<UUID> idOf(String name) {
        Objects.requireNonNull(name, "name");
        org.bukkit.entity.Player online = server.getPlayerExact(name);
        if (online != null) {
            return java.util.Optional.of(online.getUniqueId());
        }
        org.bukkit.OfflinePlayer known = server.getOfflinePlayerIfCached(name);
        return known == null ? java.util.Optional.empty() : java.util.Optional.of(known.getUniqueId());
    }

    public java.util.Optional<org.bukkit.entity.Player> online(UUID player) {
        Objects.requireNonNull(player, "player");
        return java.util.Optional.ofNullable(server.getPlayer(player));
    }

    public String of(UUID player) {
        Objects.requireNonNull(player, "player");
        String name = server.getOfflinePlayer(player).getName();
        if (name != null) {
            return name;
        }
        return remembered.apply(player).orElseGet(() -> player.toString().substring(0, SHORT_ID));
    }
}
