package com.uxplima.plots.adapter.inbound;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.application.Following;
import com.uxplima.plots.application.PlotLevels;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.social.Milestone;
import org.jspecify.annotations.NullMarked;

/**
 * Telling people what the builders they follow have done.
 *
 * <p>Each milestone is an effect list the operator writes, so a server that wants a sound writes a sound
 * and one that wants nothing writes an empty list and the milestone stops being announced. Nothing here
 * decides what a notice looks like.
 *
 * <p>Nobody who is away is told. A notice that waited would be a second store of what everybody is owed,
 * and a second store is the one that goes wrong: somebody logging in to eleven days of announcements would
 * mute the lot anyway.
 *
 * <p>The level watch is the interesting half. A level is worked out rather than stored, so there is no
 * moment when one changes and nothing to subscribe to. A sweep over every plot on the server would be the
 * size of the world; this one walks the builders somebody actually follows, which is the size of the social
 * graph. A server with fifty thousand plots and forty followed builders looks at forty builders' plots.
 *
 * <p>What each plot was at is held in memory and seeded on the first pass without telling anybody. A
 * restart therefore announces nothing, which is right: a level reached a week ago is not news, and the
 * alternative is everybody's followers being told about every plot on the server every time it starts.
 */
@NullMarked
public final class FollowNotices {

    private final Following following;
    private final PlotRepository plots;
    private final PlotLevels levels;
    private final Effects effects;
    private final Server server;
    private final Function<UUID, String> names;
    private final Supplier<Map<Milestone, List<String>>> lines;

    /** What each plot was at the last time the watch looked. Seeded without telling anybody. */
    private final Map<PlotId, Integer> lastSeen = new HashMap<>();

    public FollowNotices(
            Following following,
            PlotRepository plots,
            PlotLevels levels,
            Effects effects,
            Server server,
            Function<UUID, String> names,
            Supplier<Map<Milestone, List<String>>> lines) {
        this.following = Objects.requireNonNull(following, "following");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.levels = Objects.requireNonNull(levels, "levels");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.server = Objects.requireNonNull(server, "server");
        this.names = Objects.requireNonNull(names, "names");
        this.lines = Objects.requireNonNull(lines, "lines");
    }

    /** Tell everybody listening to {@code builder} about something they did. */
    public void tell(UUID builder, Milestone what, String about) {
        Objects.requireNonNull(builder, "builder");
        Objects.requireNonNull(what, "what");
        Objects.requireNonNull(about, "about");

        List<String> list = lines.get().getOrDefault(what, List.of());
        if (list.isEmpty()) {
            // The operator has turned this milestone off. Nothing is worked out and nobody is told.
            return;
        }
        String who = names.apply(builder);
        for (UUID follower : following.toTellAbout(builder)) {
            Player listening = server.getPlayer(follower);
            if (listening == null) {
                continue;
            }
            effects.run(listening, list, Map.of("builder", who, "what", about));
        }
    }

    /**
     * Look at the plots of the builders somebody follows, and say which have levelled up.
     *
     * <p>Runs on the async lane. Bounded by the social graph rather than by the world: {@code
     * everybodyFollowed} is the whole point of this method existing at all.
     */
    public void watchLevels() {
        boolean seeding = lastSeen.isEmpty();
        for (UUID builder : following.everybodyFollowed()) {
            for (Plot plot : plots.ownedBy(builder)) {
                int now = levels.of(plot.id()).level();
                Integer before = lastSeen.put(plot.id(), now);
                if (seeding || before == null || now <= before) {
                    continue;
                }
                tell(builder, Milestone.LEVELLED, String.valueOf(now));
            }
        }
    }

    /** How many plots the watch is keeping an eye on, which the doctor reports. */
    public int watching() {
        return lastSeen.size();
    }
}
