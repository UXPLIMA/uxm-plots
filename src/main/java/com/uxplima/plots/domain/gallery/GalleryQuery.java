package com.uxplima.plots.domain.gallery;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.uxplima.plots.domain.PlotTag;
import org.jspecify.annotations.Nullable;

/**
 * What somebody is looking for.
 *
 * <p>Four filters and an order, and every one of them is optional. The gallery a player opens with no
 * filters is this record with nothing set, so the window that draws it and the command that types it are
 * the same code path: a default is a value here rather than a branch somewhere.
 *
 * <p>Several tags mean all of them, not any of them. A player who asks for medieval and interior wants a
 * medieval interior, and an any-of filter would hand back every medieval build on the server with the
 * interiors buried in it. One tag is the common case and reads the same either way.
 *
 * @param world only this world, or null for every one of them
 * @param tags every one of these must be worn, empty for no filter at all
 * @param search a part of the plot's name or its owner's, blank for no filter at all
 * @param sort which order to read it in
 * @param unratedOnly only plots nobody has said anything about, which is what a vote tour walks
 */
public record GalleryQuery(
        @Nullable String world, Set<PlotTag> tags, String search, GallerySort sort, boolean unratedOnly) {

    /** Everything, best first. */
    public static final GalleryQuery EVERYTHING = new GalleryQuery(null, Set.of(), "", GallerySort.DEFAULT, false);

    public GalleryQuery {
        Objects.requireNonNull(tags, "tags");
        Objects.requireNonNull(search, "search");
        Objects.requireNonNull(sort, "sort");
        tags = Set.copyOf(tags);
    }

    /** Which world, when it is only one. */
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

    /** With {@code tag} on the filter, or off it when it was already on. */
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

    /**
     * Whether this card belongs in the answer.
     *
     * <p>A hidden plot is out of every query, including a staff one. The gallery is the owner's shop
     * window and hiding it is the owner closing the shutters; a member of staff who needs to find it has
     * the admin branch, which does not come through here.
     */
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
