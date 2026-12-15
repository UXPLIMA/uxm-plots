package com.uxplima.plots.adapter.inbound;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotChat {

    public static final String SPY = "uxmplots.chat.spy";

    private final Set<UUID> talking = ConcurrentHashMap.newKeySet();

    private final Map<UUID, PlotId> toldItIsClosed = new ConcurrentHashMap<>();

    public boolean toggle(UUID player) {
        Objects.requireNonNull(player, "player");
        if (talking.remove(player)) {
            return false;
        }
        talking.add(player);
        return true;
    }

    public boolean isTalkingToAPlot(UUID player) {
        Objects.requireNonNull(player, "player");
        return talking.contains(player);
    }

    public boolean tellOnceThatItIsClosed(UUID player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        return !plot.equals(toldItIsClosed.put(player, plot));
    }

    public void heardIn(UUID player) {
        Objects.requireNonNull(player, "player");
        toldItIsClosed.remove(player);
    }

    public void forget(UUID player) {
        toldItIsClosed.remove(player);
        Objects.requireNonNull(player, "player");
        talking.remove(player);
    }

    public Optional<PlotId> plotOf(UUID player, Standing standing) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(standing, "standing");
        return isTalkingToAPlot(player) ? standing.at(player) : Optional.empty();
    }

    public Set<UUID> everybodyIn(PlotId plot, Standing standing) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(standing, "standing");
        Set<UUID> here = ConcurrentHashMap.newKeySet();
        for (Map.Entry<UUID, PlotId> who : standing.everyone().entrySet()) {
            if (who.getValue().equals(plot)) {
                here.add(who.getKey());
            }
        }
        return here;
    }

    public int count() {
        return talking.size();
    }
}
