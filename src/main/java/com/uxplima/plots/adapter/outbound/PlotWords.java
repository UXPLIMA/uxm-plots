package com.uxplima.plots.adapter.outbound;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.uxplima.plots.application.PlotHonours;
import com.uxplima.plots.application.PlotLevels;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.gallery.GalleryCard;
import org.jspecify.annotations.NullMarked;

/**
 * What this plugin can say about a plot, in one vocabulary.
 *
 * <p>Two things ask: a tile in a window, and a placeholder on somebody's scoreboard. They are the same
 * question asked from two places, and a plugin that answered them separately would be a plugin where
 * {@code plot_rating} on a panel and {@code %uxmplots_plot_rating%} on a scoreboard showed different
 * numbers. That has happened in this market and it is the kind of bug nobody reports because everybody
 * assumes they misread it.
 *
 * <p>The names and the answers are one structure rather than a list beside a switch. A list can gain a name
 * the switch does not answer, and a switch can answer a name the list does not offer; a map cannot do
 * either.
 *
 * <p>Everything is read from memory. A scoreboard asks several times a second per player, from whatever
 * thread it is on, so nothing here may touch a disk, a network or the server.
 */
@NullMarked
public final class PlotWords {

    /** What a plot with no claim still answers: where it is. Everything else is a fact about a claim. */
    public static final List<String> WITHOUT_A_CLAIM = List.of("plot_id", "plot_world");

    private static final String NOBODY = "0";

    /** What separates one tag from the next on a line. */
    private static final String TAG_SEPARATOR = ", ";

    private final PlotCardSource cards;
    private final PlotRepository plots;
    private final PlotLevels levels;

    /** What each plot has won, already walked. A word never walks the archive: see PlotHonours. */
    private final PlotHonours honours;

    /** The note its owner pinned, already in memory. A word never reads the guestbook's table. */
    private final Function<PlotId, Optional<Pinned>> pinned;

    private final Clock clock;
    private final Map<String, Function<GalleryCard, String>> answers;

    /**
     * The note a plot's owner pinned, as a sign draws it.
     *
     * @param text what the visitor wrote, which the guestbook has already refused markup in
     * @param author the name of whoever wrote it
     */
    public record Pinned(String text, String author) {

        public Pinned {
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(author, "author");
        }
    }

    public PlotWords(
            PlotCardSource cards,
            PlotRepository plots,
            PlotLevels levels,
            PlotHonours honours,
            Function<PlotId, Optional<Pinned>> pinned,
            Clock clock) {
        this.cards = Objects.requireNonNull(cards, "cards");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.levels = Objects.requireNonNull(levels, "levels");
        this.honours = Objects.requireNonNull(honours, "honours");
        this.pinned = Objects.requireNonNull(pinned, "pinned");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.answers = built();
    }

    /** Every name this plugin answers about a plot, in the order they are worth reading. */
    public List<String> names() {
        return List.copyOf(answers.keySet());
    }

    /** What {@code name} says about {@code card}, or empty when it is not a name this plugin knows. */
    public String of(GalleryCard card, String name) {
        Objects.requireNonNull(card, "card");
        Objects.requireNonNull(name, "name");
        Function<GalleryCard, String> answer = answers.get(name);
        return answer == null ? "" : answer.apply(card);
    }

    /** The same, for a plot rather than a card, which is how a window opened on a free plot asks. */
    public String of(PlotId plot, String name) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(name, "name");
        if (WITHOUT_A_CLAIM.contains(name)) {
            return "plot_id".equals(name) ? plot.toString() : plot.world();
        }
        return cards.of(plot).map(card -> of(card, name)).orElse("");
    }

    /**
     * Everything this plugin can say about one plot, in one map.
     *
     * <p>A sign asks for all of it at once, because it writes a whole block of text in one go, and asking
     * name by name would work the card out again for each of eleven words. Kept in the vocabulary's own
     * order, so what a sign says reads the way the list reads.
     */
    public Map<String, String> all(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        Map<String, String> said = new LinkedHashMap<>();
        Optional<GalleryCard> card = cards.of(plot);
        for (String name : answers.keySet()) {
            said.put(name, card.map(one -> of(one, name)).orElseGet(() -> of(plot, name)));
        }
        return java.util.Collections.unmodifiableMap(said);
    }

    /** One plot as a card, which is what a window opened on a plot id needs before it can ask anything. */
    public Optional<GalleryCard> cardOf(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        return cards.of(plot);
    }

    private Map<String, Function<GalleryCard, String>> built() {
        Map<String, Function<GalleryCard, String>> map = new LinkedHashMap<>();
        map.put("plot_id", card -> card.id().toString());
        map.put("plot_world", card -> card.id().world());
        map.put("plot_owner", GalleryCard::ownerName);
        map.put("plot_name", card -> card.displayName().map(PlotName::value).orElse(""));
        // What a tile is headed with: the plot's own name, or its owner's when it has none. A gallery tile for an
        // unnamed plot had no title at all.
        map.put("plot_title", card -> card.displayName().map(PlotName::value).orElseGet(card::ownerName));
        map.put(
                "plot_members",
                card -> countOf(card.id(), plot -> plot.members().size()));
        map.put("plot_banned", card -> countOf(card.id(), plot -> plot.banned().size()));
        map.put("plot_rating", PlotWords::rating);
        map.put("plot_votes", card -> String.valueOf(card.score().votes()));
        map.put("plot_visits", card -> String.valueOf(card.visitors()));
        map.put(
                "plot_tags",
                card -> card.listing().tags().stream().map(PlotTag::id).collect(Collectors.joining(TAG_SEPARATOR)));
        map.put(
                "plot_age_days",
                card -> String.valueOf(
                        Duration.between(card.claimedAt(), clock.instant()).toDays()));
        // What it has been tipped, in every money anybody has tipped it in. Empty when nobody has, so a
        // line about tips is dropped on a plot nobody has tipped rather than drawn as a nought.
        map.put(
                "plot_tips",
                card -> card.tips().values().stream()
                        .map(ReadableMoney::plain)
                        .collect(Collectors.joining(TAG_SEPARATOR)));
        // What it has won. Two numbers and no words, because "second" is a word and this plugin writes
        // none: the operator puts their own around these in their own file.
        map.put("plot_honours", card -> {
            PlotHonours.Honour honour = honours.of(card.id());
            return honour.any() ? String.valueOf(honour.places()) : "";
        });
        map.put("plot_honours_best", card -> {
            PlotHonours.Honour honour = honours.of(card.id());
            return honour.any() ? String.valueOf(honour.best()) : "";
        });
        map.put("plot_level", card -> String.valueOf(levels.of(card.id()).level()));
        map.put("plot_level_points", card -> String.valueOf(levels.of(card.id()).points()));
        map.put("plot_level_next", card -> {
            java.util.OptionalLong left = levels.of(card.id()).toGo();
            // Empty at the top rather than a zero, which would read as a plot one point from levelling up
            // for ever. Whatever draws it decides what to say instead.
            return left.isPresent() ? String.valueOf(left.getAsLong()) : "";
        });
        // The note the owner pinned, which requirement 44 lets a plot's sign show. Empty when none is pinned,
        // so a line about it is dropped rather than drawn empty. Last on purpose: a sign fills its words in
        // this order, and a visitor's note that happened to spell another word's name must find nothing
        // left to fill.
        map.put(
                "plot_note_author",
                card -> pinned.apply(card.id()).map(Pinned::author).orElse(""));
        map.put("plot_note", card -> pinned.apply(card.id()).map(Pinned::text).orElse(""));
        // Kept in the order it was written rather than copied into an immutable map, because Map.copyOf
        // salts its walk order per run and this list is what a window and a set of docs are read in.
        return java.util.Collections.unmodifiableMap(map);
    }

    /**
     * The average, or nothing when nobody has said anything.
     *
     * <p>Empty rather than a zero. A plot drawn as nought out of five reads as bad, and a plot nobody has
     * rated is not bad: it is unseen, which is the opposite thing. Whatever draws it decides what to put in
     * its place, because only it knows the reader's language.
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
     * <p>Two names are not on the card and should not be: how many people are trusted on a plot is worth
     * one lookup when somebody asks about that plot, and putting it on every card would read the member
     * list of every claimed plot on the server to draw nine tiles.
     */
    private String countOf(PlotId id, java.util.function.ToIntFunction<com.uxplima.plots.domain.Plot> how) {
        return plots.find(id).map(plot -> String.valueOf(how.applyAsInt(plot))).orElse(NOBODY);
    }
}
