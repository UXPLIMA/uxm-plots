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

@NullMarked
public final class PlotWords {

    public static final List<String> WITHOUT_A_CLAIM = List.of("plot_id", "plot_world");

    private static final String NOBODY = "0";

    private static final String TAG_SEPARATOR = ", ";

    private final PlotCardSource cards;
    private final PlotRepository plots;
    private final PlotLevels levels;

    private final PlotHonours honours;

    private final Function<PlotId, Optional<Pinned>> pinned;

    private final Clock clock;
    private final Map<String, Function<GalleryCard, String>> answers;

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

    public List<String> names() {
        return List.copyOf(answers.keySet());
    }

    public String of(GalleryCard card, String name) {
        Objects.requireNonNull(card, "card");
        Objects.requireNonNull(name, "name");
        Function<GalleryCard, String> answer = answers.get(name);
        return answer == null ? "" : answer.apply(card);
    }

    public String of(PlotId plot, String name) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(name, "name");
        if (WITHOUT_A_CLAIM.contains(name)) {
            return "plot_id".equals(name) ? plot.toString() : plot.world();
        }
        return cards.of(plot).map(card -> of(card, name)).orElse("");
    }

    public Map<String, String> all(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        Map<String, String> said = new LinkedHashMap<>();
        Optional<GalleryCard> card = cards.of(plot);
        for (String name : answers.keySet()) {
            said.put(name, card.map(one -> of(one, name)).orElseGet(() -> of(plot, name)));
        }
        return java.util.Collections.unmodifiableMap(said);
    }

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
        map.put(
                "plot_tips",
                card -> card.tips().values().stream()
                        .map(ReadableMoney::plain)
                        .collect(Collectors.joining(TAG_SEPARATOR)));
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
            return left.isPresent() ? String.valueOf(left.getAsLong()) : "";
        });
        map.put(
                "plot_note_author",
                card -> pinned.apply(card.id()).map(Pinned::author).orElse(""));
        map.put("plot_note", card -> pinned.apply(card.id()).map(Pinned::text).orElse(""));
        return java.util.Collections.unmodifiableMap(map);
    }

    private static String rating(GalleryCard card) {
        return card.score().rated()
                ? String.format(Locale.ROOT, "%.1f", card.score().average())
                : "";
    }

    private String countOf(PlotId id, java.util.function.ToIntFunction<com.uxplima.plots.domain.Plot> how) {
        return plots.find(id).map(plot -> String.valueOf(how.applyAsInt(plot))).orElse(NOBODY);
    }
}
