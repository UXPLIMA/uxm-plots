package com.uxplima.plots.adapter.inbound;

import java.util.Map;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Who is standing in which plot, and for how long.
 *
 * <p>An interface rather than the tracker itself, because two things already ask it and neither of them
 * cares how it is kept: the rating rule asks whether somebody has actually looked at a build, and the visit
 * counter asks who is where. Both are rules, and a rule proved against a map says more than a rule proved
 * against a server.
 */
@NullMarked
public interface Standing {

    /** How long {@code player} has been standing in {@code plot}, in seconds. Zero when they are elsewhere. */
    long secondsIn(UUID player, PlotId plot);

    /** Everybody who is standing in a plot right now, and which one. */
    Map<UUID, PlotId> everyone();
}
