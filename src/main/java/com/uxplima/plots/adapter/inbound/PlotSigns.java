package com.uxplima.plots.adapter.inbound;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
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
import com.uxplima.uxmlib.hologram.Hologram;
import com.uxplima.uxmlib.hologram.HologramManager;
import com.uxplima.uxmlib.hologram.Holograms;
import com.uxplima.uxmlib.packet.display.ViewerText;
import org.jspecify.annotations.NullMarked;

/**
 * The sign floating over a plot's entrance: who built it, what it is called, what people think of it.
 *
 * <p><b>One exists only where somebody can see it.</b> A hologram is an entity, and a plugin that put one
 * over every claimed plot would put fifty thousand entities into a server with fifty thousand plots: they
 * would be spawned at boot, ticked for ever, and seen by nobody. So the sweep walks the people online
 * rather than the plots, puts a sign over the plots near each of them, and takes down the ones nobody is
 * near. The count is bounded by how many players are on and how far they can see, which is a number an
 * operator can reason about.
 *
 * <p>The lines are the operator's, written in one file, with the same words a window and a placeholder use.
 * They are not message keys and there is no per-language question here, deliberately: a hologram carries
 * one text for everybody standing near it, and what goes over the plots on a server is a thing the operator
 * writes once rather than a sentence this plugin translates.
 *
 * <p>The owner turns it off with the {@code hologram} flag, like any other flag. A sign nobody asked for
 * floating over somebody's gate is a sign they will ask staff to remove one at a time.
 */
@NullMarked
public final class PlotSigns {

    /** Where along the plot a sign hangs: the middle of its low-z edge, which is one predictable place. */
    private static final double HALF = 0.5d;

    private final Server server;
    private final HologramManager holograms;
    private final PlotRepository plots;
    private final PlotWorlds worlds;
    private final PlotWords words;
    private final SignFile file;
    private final Supplier<Integer> radius;
    private final BiFunction<Audience, String, String> read;
    private final ViewerText viewerText;

    /** Which plots have a sign up, so one is not spawned twice and every one is taken down once. */
    private final Map<PlotId, Hologram> up = new HashMap<>();

    /**
     * The look each sign in the air was put up in, empty for the operator's own.
     *
     * <p>The look is part of how a sign is built, not of its text, so redrawing the text never changed it. An
     * owner who bought a hologram theme and chose it saw the old one until everybody walked away and the sign
     * came down, and a plot sold kept the seller's. Held so a sign whose look has changed is put up again.
     */
    private final Map<PlotId, String> worn = new HashMap<>();

    public PlotSigns(
            Server server,
            HologramManager holograms,
            PlotRepository plots,
            PlotWorlds worlds,
            PlotWords words,
            SignFile file,
            Supplier<Integer> radius,
            BiFunction<Audience, String, String> read,
            ViewerText viewerText) {
        this.server = Objects.requireNonNull(server, "server");
        this.holograms = Objects.requireNonNull(holograms, "holograms");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.words = Objects.requireNonNull(words, "words");
        this.file = Objects.requireNonNull(file, "file");
        this.radius = Objects.requireNonNull(radius, "radius");
        this.read = Objects.requireNonNull(read, "read");
        this.viewerText = Objects.requireNonNull(viewerText, "viewerText");
    }

    /**
     * Put a sign over every plot somebody is near, take down the rest, and redraw what is up.
     *
     * <p>Runs on the global region: it spawns and removes entities and reads the roster. Cheap, because it
     * walks the people online and not the plots.
     */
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
            // Removed rather than left standing. A hologram let go of without being removed is an entity
            // nothing owns, ticking in a chunk nobody is in, until somebody finds it a month later.
            viewerText.unbind(held.getValue().entity());
            held.getValue().remove();
            worn.remove(held.getKey());
            return true;
        });
    }

    /** Take every sign down, which shutting down and turning the setting off both do. */
    public void takeEverythingDown() {
        up.values().forEach(sign -> viewerText.unbind(sign.entity()));
        up.values().forEach(Hologram::remove);
        up.clear();
        worn.clear();
    }

    /** How many signs are up, which the doctor reports. */
    public int standing() {
        return up.size();
    }

    /**
     * Which plots this player is near enough to read a sign on.
     *
     * <p>Counted in plots rather than in blocks, so an operator who makes their plots bigger does not have
     * to change this to keep the same number of signs in the air.
     */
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
                // The plot a square belongs to, which for a merged square is its group's root. The plot store
                // answers every member of a merge with the root's plot, so asked square by square a merge of
                // four hung four identical signs; one build wears one sign, over its root's entrance.
                plots.find(PlotId.of(world.world(), x, z))
                        .filter(PlotSigns::wearsOne)
                        .ifPresent(plot -> found.add(plot.id()));
            }
        }
        return found;
    }

    /** Whether this plot has somebody's build on it and its owner has left the sign switched on. */
    private static boolean wearsOne(com.uxplima.plots.domain.Plot plot) {
        return plot.flag(PlotFlag.HOLOGRAM).orElse(PlotFlag.HOLOGRAM.shippedDefault());
    }

    /**
     * Which theme this plot's owner chose, or nothing.
     *
     * <p>Read where the sign is built rather than sent to anybody, which is what makes this the odd one
     * of the five personality choices: the other four are shown to whoever is standing in the plot and
     * this one is read by everybody outside it.
     */
    private @org.jspecify.annotations.Nullable String themeOn(PlotId id) {
        return plots.find(id)
                .flatMap(plot -> plot.personality().chosenHologram())
                .orElse(null);
    }

    /** Put one up, or redraw the one that is already there. */
    private void draw(PlotId id) {
        Map<String, String> filled = words.all(id);
        // The entity's own text is read in the server's language; each viewer is sent theirs on top of it.
        List<Component> lines = file.linesFor(filled, line -> read.apply(Audience.empty(), line));
        if (lines.isEmpty()) {
            return;
        }
        String look = Objects.requireNonNullElse(themeOn(id), "");
        Hologram held = up.get(id);
        if (held != null && look.equals(worn.get(id))) {
            // Redrawn rather than respawned. A sign that was taken down and put back every few seconds
            // would flicker for everybody standing near it.
            held.setText(Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), lines));
            readEach(held, filled);
            return;
        }
        if (held != null) {
            // Its look has changed, which only a new sign can wear. Once, when it changes, so no flicker.
            takeDown(held);
            up.remove(id);
        }
        Location where = entranceOf(id).orElse(null);
        if (where == null) {
            return;
        }
        Holograms.Builder builder = Holograms.builder();
        lines.forEach(builder::line);
        // The theme the owner chose, or the operator's own look when they chose none. Requirement seventy
        // one sells hologram themes and requirement thirty two says the appearance is the operator's: the
        // themes are theirs to write and which one a plot wears is the owner's to pick out of them.
        file.appearanceOf(themeOn(id)).applyTo(builder);
        Hologram spawned = holograms.spawn(builder, where);
        up.put(id, spawned);
        worn.put(id, look);
        readEach(spawned, filled);
    }

    /**
     * Send each player who sees the sign their own copy: a line written as {@code @key} read in their language.
     * The entity's own text is the server's language, which a viewer sees only until their copy arrives.
     */
    private void readEach(Hologram sign, Map<String, String> filled) {
        viewerText.bind(
                sign.entity(),
                viewer -> Component.join(
                        net.kyori.adventure.text.JoinConfiguration.newlines(),
                        file.linesFor(filled, line -> read.apply(viewer, line))));
    }

    private void takeDown(Hologram sign) {
        viewerText.unbind(sign.entity());
        sign.remove();
    }

    /**
     * Where a plot's sign hangs: over the middle of its low-z edge, at the height the operator set.
     *
     * <p>One predictable place rather than a guess at which side the road is on. A plot in the middle of a
     * grid has road on all four sides, so there is no entrance to find, and a rule somebody can walk to and
     * check beats a rule that is right more often.
     */
    private Optional<Location> entranceOf(PlotId id) {
        PlotWorldSpec spec = worlds.find(id.world()).orElse(null);
        World in = server.getWorld(id.world());
        if (spec == null || in == null) {
            return Optional.empty();
        }
        PlotBounds bounds = spec.grid().bounds(id.coordinates());
        double x = (bounds.minX() + bounds.maxX() + 1) / 2.0d;
        double y = spec.layers().walkableY() + file.height();
        return Optional.of(new Location(in, x, y, bounds.minZ() + HALF));
    }
}
