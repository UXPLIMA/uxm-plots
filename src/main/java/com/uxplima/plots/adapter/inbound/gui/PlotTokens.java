package com.uxplima.plots.adapter.inbound.gui;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

import com.uxplima.plots.adapter.outbound.PlotCardSource;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import org.jspecify.annotations.NullMarked;

/**
 * Every word a window of this plugin may write, and where the answer comes from.
 *
 * <p>A tile asks two things at once. A tile on a gallery row is about the row under it; a tile on the panel
 * is about the plot the viewer is standing on. Both of them mean the same thing by {@code plot_owner}, so
 * both are answered here and neither window decides what the word means. Two windows with their own idea of
 * one name is two places for the rating on a row and the rating on a panel to disagree.
 *
 * <p>Whichever way in, the answer comes off one {@link GalleryCard}. The row already is one. A window opened
 * on a plot id builds one, through the same source the gallery reads, which is why a card is built rather
 * than cached: it is how the panel and the row are made to agree by construction.
 *
 * <p>The names are written out rather than discovered, because the engine resolves every registered name
 * once per draw and a name nobody registered cannot be resolved at all. Writing them here also makes the
 * list checkable: {@code MenuBindings.validate} reports a file that writes a word this plugin does not
 * answer when the menus are read, and not on the click that would have reached it.
 *
 * <p>A name this context cannot answer is left as it was written rather than blanked. A {@code plot_owner}
 * on a window about no plot shows as it was written, which is the cue that the line is on the wrong tile.
 */
@NullMarked
public final class PlotTokens {

    /**
     * Every name a row or a window answers.
     *
     * <p>None of them is a role of {@code theme.conf}. A name that was both would be read as a colour on one
     * line and as a value on the next, and worse, the style pass expands a role when the catalogue is
     * loaded, where no value exists yet: the word would be gone before a renderer ever asked for it.
     */
    public static final List<String> NAMES = List.of(
            "plot_id",
            "plot_world",
            "plot_owner",
            "plot_name",
            "plot_members",
            "plot_banned",
            "plot_rating",
            "plot_votes",
            "plot_visits",
            "plot_tags",
            "plot_age_days");

    /** What separates one tag from the next on a line. */
    private static final String TAG_SEPARATOR = ", ";

    private static final String NOBODY = "0";

    /**
     * The two names a free plot still answers.
     *
     * <p>Everything else is a fact about a claim: an owner, a rating, a visit count. A free plot has none
     * of them, and drawing a zero would say the plot is bad rather than that it is nobody's.
     */
    private static final List<String> WITHOUT_A_CLAIM = List.of("plot_id", "plot_world");

    private final PlotCardSource cards;
    private final PlotRepository plots;
    private final Clock clock;

    public PlotTokens(PlotCardSource cards, PlotRepository plots, Clock clock) {
        this.cards = Objects.requireNonNull(cards, "cards");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Teach the engine every name, once, at wiring time. */
    public void register(MenuBindings bindings) {
        Objects.requireNonNull(bindings, "bindings");
        for (String name : NAMES) {
            bindings.placeholder(name, context -> answer(context, name));
        }
    }

    /**
     * What this window or this row is about.
     *
     * <p>The row wins where both hold one, because a tile drawn on a row is about that row. The panel's own
     * tiles sit outside every list, so they read the subject and nothing competes for them.
     */
    public Optional<GalleryCard> cardOf(MenuContext context) {
        Object entry = context.entry().orElse(null);
        if (entry instanceof GalleryCard card) {
            return Optional.of(card);
        }
        Object subject = context.subjectRaw().orElse(null);
        return subject instanceof PlotId id ? cards.of(id) : Optional.empty();
    }

    /**
     * Where a plot is, which two names answer even when nobody owns it.
     *
     * <p>The panel is drawn on a free plot too, and it should be: somebody standing on one wants to be told
     * it is free. So the id and the world come off the plot itself, and everything else, which is a fact
     * about a claim, comes off the card and reads empty when there is no claim to read.
     */
    private Optional<PlotId> plotOf(MenuContext context) {
        Object entry = context.entry().orElse(null);
        if (entry instanceof GalleryCard card) {
            return Optional.of(card.id());
        }
        Object subject = context.subjectRaw().orElse(null);
        return subject instanceof PlotId id ? Optional.of(id) : Optional.empty();
    }

    private String answer(MenuContext context, String name) {
        if (WITHOUT_A_CLAIM.contains(name)) {
            return plotOf(context)
                    .map(id -> "plot_id".equals(name) ? id.toString() : id.world())
                    .orElse("");
        }
        return cardOf(context).map(card -> answer(card, name)).orElse("");
    }

    private String answer(GalleryCard card, String name) {
        return switch (name) {
            case "plot_owner" -> card.ownerName();
            case "plot_name" -> card.displayName().map(PlotName::value).orElse("");
            case "plot_members" -> countOf(card.id(), plot -> plot.members().size());
            case "plot_banned" -> countOf(card.id(), plot -> plot.banned().size());
            case "plot_rating" -> rating(card);
            case "plot_votes" -> String.valueOf(card.score().votes());
            case "plot_visits" -> String.valueOf(card.visitors());
            case "plot_tags" ->
                card.listing().tags().stream().map(PlotTag::id).collect(Collectors.joining(TAG_SEPARATOR));
            case "plot_age_days" ->
                String.valueOf(
                        Duration.between(card.claimedAt(), clock.instant()).toDays());
            default -> "";
        };
    }

    /**
     * The average, or nothing when nobody has said anything.
     *
     * <p>Empty rather than a zero. A plot drawn as nought out of five reads as bad, and a plot nobody has
     * rated is not bad: it is unseen, which is the opposite thing and the whole reason for a random button.
     * The window file decides what to write in its place.
     */
    private static String rating(GalleryCard card) {
        // One place. A rating reads 4.3 and not 4.2857142857, which is a number nobody asked for.
        return card.score().rated()
                ? String.format(Locale.ROOT, "%.1f", card.score().average())
                : "";
    }

    /**
     * A count off the plot itself.
     *
     * <p>Two names are not on the card and should not be: how many people are trusted on a plot is a panel
     * fact, and putting it on every row would have the gallery read the member list of every claimed plot on
     * the server to draw nine tiles.
     */
    private String countOf(PlotId id, ToIntFunction<Plot> how) {
        return plots.find(id).map(plot -> String.valueOf(how.applyAsInt(plot))).orElse(NOBODY);
    }
}
