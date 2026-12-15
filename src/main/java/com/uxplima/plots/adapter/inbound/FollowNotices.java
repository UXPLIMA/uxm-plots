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

@NullMarked
public final class FollowNotices {

    private final Following following;
    private final PlotRepository plots;
    private final PlotLevels levels;
    private final Effects effects;
    private final Server server;
    private final Function<UUID, String> names;
    private final Supplier<Map<Milestone, List<String>>> lines;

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

    public void tell(UUID builder, Milestone what, String about) {
        Objects.requireNonNull(builder, "builder");
        Objects.requireNonNull(what, "what");
        Objects.requireNonNull(about, "about");

        List<String> list = lines.get().getOrDefault(what, List.of());
        if (list.isEmpty()) {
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

    public int watching() {
        return lastSeen.size();
    }
}
