package com.uxplima.plots.adapter.outbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Server;
import org.bukkit.plugin.RegisteredServiceProvider;

import com.uxplima.plots.application.port.NoteFilter;
import org.jspecify.annotations.NullMarked;

/**
 * Whatever plugin on this server has offered to read a guestbook note before it is written.
 *
 * <p>The server's own service manager is the hook. A filtering plugin registers a {@link NoteFilter} and
 * this finds it; nothing registered is a server where every note is written as it was typed, which is what
 * every server does until somebody plugs something in.
 *
 * <p><b>Looked up on every note rather than held.</b> A plugin that enables after this one is still found,
 * one that is reloaded is found again, and one that goes away is let go without this plugin holding a
 * reference to a class from a jar that has been closed. The lookup is a map read.
 */
@NullMarked
public final class NoteFilters {

    private final Server server;

    public NoteFilters(Server server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    /** The filter this server is running, or the one that allows everything. */
    public NoteFilter current() {
        return NoteFilter.orEverything(
                registered().map(RegisteredServiceProvider::getProvider).orElse(null));
    }

    /**
     * Which plugin is filtering, for the doctor to report.
     *
     * <p>An operator who installed a filter and sees nothing here has installed it and it is not running,
     * which is the one thing about a hook that is worth being able to ask.
     */
    public Optional<String> filteredBy() {
        return registered().map(found -> found.getPlugin().getName());
    }

    private Optional<RegisteredServiceProvider<NoteFilter>> registered() {
        return Optional.ofNullable(server.getServicesManager().getRegistration(NoteFilter.class));
    }
}
