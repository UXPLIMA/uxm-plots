package com.uxplima.plots.adapter.inbound.gui;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.adapter.outbound.PlotWords;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import org.jspecify.annotations.NullMarked;

/**
 * Every word a window of this plugin may write, wired to the engine.
 *
 * <p>The words themselves are not here. {@link PlotWords} holds them, and a placeholder on somebody's
 * scoreboard reads the same ones, so {@code plot_rating} on a panel and {@code %uxmplots_plot_rating%} in
 * a tab list cannot show different numbers.
 *
 * <p>What is here is the one thing a window needs and a scoreboard does not: working out what the tile
 * under the cursor is about. A tile on a gallery row is about the row; a tile on the panel is about the
 * plot the window was opened on. The row wins where both hold one, because a tile drawn on a row is about
 * that row.
 *
 * <p>The names are registered rather than discovered, because the engine resolves every registered name
 * once per draw and a name nobody registered cannot be resolved at all. Registering them from the
 * vocabulary rather than from a list here is what keeps the two in step: a word added there is a word
 * every window can write the same day.
 */
@NullMarked
public final class PlotTokens {

    private final PlotWords words;

    public PlotTokens(PlotWords words) {
        this.words = Objects.requireNonNull(words, "words");
    }

    /** Teach the engine every name, once, at wiring time. */
    public void register(MenuBindings bindings) {
        Objects.requireNonNull(bindings, "bindings");
        for (String name : words.names()) {
            bindings.placeholder(name, context -> answer(context, name));
        }
    }

    /** What this window or this row is about, when it is about a plot at all. */
    public Optional<GalleryCard> cardOf(MenuContext context) {
        Object entry = context.entry().orElse(null);
        if (entry instanceof GalleryCard card) {
            return Optional.of(card);
        }
        return plotOf(context).flatMap(words::cardOf);
    }

    /**
     * Which plot, which two names answer even when nobody owns it.
     *
     * <p>The panel is drawn on a free plot too, and it should be: somebody standing on one wants to be told
     * it is free. So the id and the world come off the plot itself, and everything else, which is a fact
     * about a claim, reads empty when there is no claim to read.
     */
    private static Optional<PlotId> plotOf(MenuContext context) {
        Object entry = context.entry().orElse(null);
        if (entry instanceof GalleryCard card) {
            return Optional.of(card.id());
        }
        // A row of a player's own plots is a plot by its id, and a tile drawn on it is about that plot.
        if (entry instanceof PlotId id) {
            return Optional.of(id);
        }
        Object subject = context.subjectRaw().orElse(null);
        return subject instanceof PlotId id ? Optional.of(id) : Optional.empty();
    }

    private String answer(MenuContext context, String name) {
        Object entry = context.entry().orElse(null);
        if (entry instanceof GalleryCard card) {
            return words.of(card, name);
        }
        return plotOf(context).map(plot -> words.of(plot, name)).orElse("");
    }
}
