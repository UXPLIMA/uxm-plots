package com.uxplima.plots.adapter.outbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Server;
import org.bukkit.plugin.RegisteredServiceProvider;

import com.uxplima.plots.application.port.NoteFilter;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class NoteFilters {

    private final Server server;

    public NoteFilters(Server server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    public NoteFilter current() {
        return NoteFilter.orEverything(
                registered().map(RegisteredServiceProvider::getProvider).orElse(null));
    }

    public Optional<String> filteredBy() {
        return registered().map(found -> found.getPlugin().getName());
    }

    private Optional<RegisteredServiceProvider<NoteFilter>> registered() {
        return Optional.ofNullable(server.getServicesManager().getRegistration(NoteFilter.class));
    }
}
