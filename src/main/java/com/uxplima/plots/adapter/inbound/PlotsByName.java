package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * The plot somebody typed, by its id or by the name its owner gave it.
 *
 * <p>Requirement seven: a name sits on top of the id and every command takes either. Names existed, were
 * stored, were drawn on the hologram and were the thing a player says to another out loud, and <b>nothing
 * could be addressed by one</b>. A player who named their build told a friend a word that no command
 * accepted, and the answer they got was that it is not a plot.
 *
 * <p>One class rather than one method in each command, because two commands answering the same question
 * differently is how a name works in one place and not the other, and the player who finds that has no way
 * to tell which of the two is the bug.
 *
 * <p><b>The id is tried first because it cannot be ambiguous.</b> A name can be, and the brief does not ask
 * names to be unique: two people naming their builds "Cathedral" is not a mistake either of them made. So
 * several matches are said out loud with their ids rather than settled by a rule nobody wrote down. Picking
 * the nearest, or the newest, or the highest rated would each be defensible and none of them is in the
 * brief, which is exactly when a plugin should ask rather than choose.
 */
@NullMarked
public final class PlotsByName {

    private final PlotRepository plots;
    private final Messages messages;

    public PlotsByName(PlotRepository plots, Messages messages) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    /**
     * What they meant, or nothing when it cannot be told, with the refusal already said.
     *
     * <p>Reads the plot store, so it belongs on the async lane like every other read of it.
     */
    public Optional<PlotId> of(Player who, String written) {
        return of(who, written, Keys.PLOT_UNKNOWN_PLOT);
    }

    /**
     * The same, saying {@code unknown} when nothing is called that.
     *
     * <p>A visit tries a player first, so by the time it asks here the word was not a player either, and the line
     * has to say both.
     */
    public Optional<PlotId> of(Player who, String written, Keys unknown) {
        Objects.requireNonNull(who, "who");
        Objects.requireNonNull(written, "written");
        Objects.requireNonNull(unknown, "unknown");

        Optional<PlotId> parsed = PlotId.parse(written);
        if (parsed.isPresent()) {
            return parsed;
        }
        List<Plot> named = plots.named(written);
        if (named.isEmpty()) {
            messages.send(who, unknown, Text.placeholder("input", written));
            return Optional.empty();
        }
        if (named.size() > 1) {
            messages.send(
                    who,
                    Keys.PLOT_SEVERAL_NAMED,
                    Text.placeholder("input", written),
                    Text.placeholder("plots", idsOf(named)));
            return Optional.empty();
        }
        return Optional.of(named.get(0).id());
    }

    /** The ids, so the player can say which one rather than guess. */
    private static String idsOf(List<Plot> named) {
        return named.stream()
                .map(plot -> plot.id().toString())
                .reduce((left, right) -> left + ", " + right)
                .orElse("");
    }
}
