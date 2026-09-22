package com.uxplima.plots.application.port;

import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.across.Handoff;
import org.jspecify.annotations.NullMarked;

/**
 * Which server runs which plot world, and who is on their way somewhere.
 *
 * <p>A plot world lives on exactly one server, which is what makes a visit across the estate answerable
 * at all: find the server that has the world, send the player there, and leave a note for it.
 */
@NullMarked
public interface AcrossServers {

    /** Say that this server runs these worlds, now. Written again on a timer, so a server that goes away ages out. */
    void hereIAm(String server, java.util.Collection<String> worlds);

    /** Which server runs a world, when one does and has said so recently. */
    Optional<String> whoHas(String world);

    /**
     * Leave a note for wherever somebody is going.
     *
     * <p>Written before the transfer. A note written afterwards is a note for a transfer that may already
     * have happened, and the player lands with nothing waiting for them.
     */
    void onTheirWay(Handoff handoff);

    /**
     * Take the note left for somebody, if there is one.
     *
     * <p>Taken rather than read: whoever asks has the only copy afterwards, so a note cannot be acted on
     * twice and cannot be left behind by a server that decided not to use it.
     */
    Optional<Handoff> arriving(UUID player);

    /** Every plot the estate knows about somewhere, which the doctor counts. */
    int worldsKnown();

    /** Where this world is, as a plot's world, for a line somebody reads. */
    default Optional<String> whoHas(PlotId plot) {
        return whoHas(plot.world());
    }
}
