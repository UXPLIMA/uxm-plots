package com.uxplima.plots.domain.gallery;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.uxplima.plots.domain.PlotTag;
import org.jspecify.annotations.Nullable;

public record GalleryQuery(
        @Nullable String world, Set<PlotTag> tags, String search, GallerySort sort, boolean unratedOnly) {

    public static final GalleryQuery EVERYTHING = new GalleryQuery(null, Set.of(), "", GallerySort.DEFAULT, false);

    public GalleryQuery {
        Objects.requireNonNull(tags, "tags");
        Objects.requireNonNull(search, "search");
        Objects.requireNonNull(sort, "sort");
        tags = Set.copyOf(tags);
    }

    public Optional<String> inWorld() {
        return Optional.ofNullable(world);
    }

    public GalleryQuery sortedBy(GallerySort changed) {
        return new GalleryQuery(world, tags, search, changed, unratedOnly);
    }

    public GalleryQuery inWorld(@Nullable String changed) {
        return new GalleryQuery(changed, tags, search, sort, unratedOnly);
    }

    public GalleryQuery searchingFor(String changed) {
        return new GalleryQuery(world, tags, changed, sort, unratedOnly);
    }

    public GalleryQuery togglingTag(PlotTag tag) {
        Objects.requireNonNull(tag, "tag");
        java.util.Set<PlotTag> changed = new java.util.TreeSet<>(tags);
        if (!changed.remove(tag)) {
            changed.add(tag);
        }
        return new GalleryQuery(world, changed, search, sort, unratedOnly);
    }

    public GalleryQuery unratedOnly(boolean changed) {
        return new GalleryQuery(world, tags, search, sort, changed);
    }

    public boolean accepts(GalleryCard card) {
        Objects.requireNonNull(card, "card");
        if (!card.listing().listed()) {
            return false;
        }
        if (world != null && !card.id().world().equals(world)) {
            return false;
        }
        if (!card.listing().wearsAll(tags)) {
            return false;
        }
        if (unratedOnly && card.score().rated()) {
            return false;
        }
        return card.answersTo(search);
    }
}
