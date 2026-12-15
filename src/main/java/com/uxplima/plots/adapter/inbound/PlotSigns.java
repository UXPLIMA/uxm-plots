package com.uxplima.plots.adapter.inbound;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;

import com.uxplima.plots.adapter.outbound.PlotWords;
import com.uxplima.plots.adapter.outbound.SignFile;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.packet.display.HologramPackets;
import com.uxplima.uxmlib.packet.display.PacketHologram;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotSigns {

    private static final double HALF = 0.5d;

    private final Server server;
    private final Scheduler scheduler;
    private final HologramPackets packets;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final PlotWords words;
    private final SignFile file;
    private final Supplier<Integer> radius;
    private final BiFunction<Audience, String, String> read;

    private final Map<PlotId, Sign> up = new HashMap<>();

    private record Sign(PacketHologram hologram, String look, AtomicReference<Map<String, String>> words) {}

    public PlotSigns(
            Server server,
            Scheduler scheduler,
            HologramPackets packets,
            PlotRepository plots,
            PlotWorlds worlds,
            PlotWords words,
            SignFile file,
            Supplier<Integer> radius,
            BiFunction<Audience, String, String> read) {
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.packets = Objects.requireNonNull(packets, "packets");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.words = Objects.requireNonNull(words, "words");
        this.file = Objects.requireNonNull(file, "file");
        this.radius = Objects.requireNonNull(radius, "radius");
        this.read = Objects.requireNonNull(read, "read");
    }

    public void sweep() {
        if (!file.enabled()) {
            takeEverythingDown();
            return;
        }
        Set<PlotId> wanted = new LinkedHashSet<>();
        for (Player player : server.getOnlinePlayers()) {
            wanted.addAll(plotsNear(player));
        }
        for (PlotId plot : wanted) {
            draw(plot);
        }
        up.entrySet().removeIf(held -> {
            if (wanted.contains(held.getKey())) {
                return false;
            }
            held.getValue().hologram().remove();
            return true;
        });
    }

    public void takeEverythingDown() {
        up.values().forEach(sign -> sign.hologram().remove());
        up.clear();
    }

    public int standing() {
        return up.size();
    }

    private Set<PlotId> plotsNear(Player player) {
        Location standing = player.getLocation();
        if (standing == null) {
            return Set.of();
        }
        PlotWorldSpec world = worlds.find(player.getWorld().getName()).orElse(null);
        if (world == null) {
            return Set.of();
        }
        PlotCoordinates middle = world.grid().nearestPlot(standing.getBlockX(), standing.getBlockZ());
        Set<PlotId> found = new LinkedHashSet<>();
        int reach = radius.get();
        for (int x = middle.x() - reach; x <= middle.x() + reach; x++) {
            for (int z = middle.z() - reach; z <= middle.z() + reach; z++) {
                plots.find(PlotId.of(world.world(), x, z))
                        .filter(PlotSigns::wearsOne)
                        .ifPresent(plot -> found.add(plot.id()));
            }
        }
        return found;
    }

    private static boolean wearsOne(com.uxplima.plots.domain.Plot plot) {
        return plot.flag(PlotFlag.HOLOGRAM).orElse(PlotFlag.HOLOGRAM.shippedDefault());
    }

    private @org.jspecify.annotations.Nullable String themeOn(PlotId id) {
        return plots.find(id)
                .flatMap(plot -> plot.personality().chosenHologram())
                .orElse(null);
    }

    private void draw(PlotId id) {
        Map<String, String> filled = words.all(id);
        if (file.linesFor(filled, line -> read.apply(Audience.empty(), line)).isEmpty()) {
            return;
        }
        String look = Objects.requireNonNullElse(themeOn(id), "");
        Sign held = up.get(id);
        if (held != null && look.equals(held.look())) {
            held.words().set(filled);
            return;
        }
        if (held != null) {
            held.hologram().remove();
            up.remove(id);
        }
        SignFile.Look worn = file.appearanceOf(themeOn(id));
        Location where = entranceOf(id, worn).orElse(null);
        if (where == null) {
            return;
        }
        AtomicReference<Map<String, String>> reading = new AtomicReference<>(filled);
        PacketHologram hung = PacketHologram.show(
                packets,
                scheduler,
                where,
                worn.appearance(),
                viewer -> List.of(signFor(Objects.requireNonNull(reading.get(), "words"), viewer)));
        up.put(id, new Sign(hung, look, reading));
    }

    private Component signFor(Map<String, String> filled, Player viewer) {
        return Component.join(
                net.kyori.adventure.text.JoinConfiguration.newlines(),
                file.linesFor(filled, line -> read.apply(viewer, line)));
    }

    private Optional<Location> entranceOf(PlotId id, SignFile.Look look) {
        PlotWorldSpec spec = worlds.find(id.world()).orElse(null);
        World in = server.getWorld(id.world());
        if (spec == null || in == null) {
            return Optional.empty();
        }
        PlotBounds bounds = spec.grid().bounds(id.coordinates());
        double x = (bounds.minX() + bounds.maxX() + 1) / 2.0d;
        double y = spec.layers().walkableY() + file.height();
        return Optional.of(new Location(in, x, y, bounds.minZ() + HALF, look.yaw(), look.pitch()));
    }
}
