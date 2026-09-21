package com.uxplima.plots.domain;

import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.jspecify.annotations.NullMarked;

/**
 * How a plot presents itself: whether the gallery shows it, who may come, and what it calls itself.
 *
 * <p>These three travel together because they are one decision an owner makes in one window, and keeping
 * them together keeps {@link Plot} readable: a record with eleven components is a record nobody can hold
 * in their head, and the three that answer "who sees this and who may come" are a thing with a name.
 *
 * @param policy who may arrive
 * @param hidden whether the gallery leaves it out entirely
 * @param tags the words it wears, sorted, so two plots with the same tags read the same way everywhere
 */
@NullMarked
public record PlotListing(VisitPolicy policy, boolean hidden, Set<PlotTag> tags) {

    /** What a plot has the moment it is claimed: open, listed, and wearing nothing. */
    public static final PlotListing DEFAULT = new PlotListing(VisitPolicy.DEFAULT, false, Set.of());

    public PlotListing {
        Objects.requireNonNull(policy, "policy");
        Objects.requireNonNull(tags, "tags");
        tags = sorted(tags);
    }

    /** Whether the gallery may show this plot at all. */
    public boolean listed() {
        return !hidden;
    }

    public boolean wears(PlotTag tag) {
        Objects.requireNonNull(tag, "tag");
        return tags.contains(tag);
    }

    /** Whether every one of {@code wanted} is worn, which is what a filter over several tags asks. */
    public boolean wearsAll(Set<PlotTag> wanted) {
        Objects.requireNonNull(wanted, "wanted");
        return tags.containsAll(wanted);
    }

    public PlotListing withPolicy(VisitPolicy changed) {
        return new PlotListing(changed, hidden, tags);
    }

    public PlotListing withHidden(boolean changed) {
        return new PlotListing(policy, changed, tags);
    }

    /** The same listing wearing {@code tag}, which is itself when it already does. */
    public PlotListing withTag(PlotTag tag) {
        Objects.requireNonNull(tag, "tag");
        if (tags.contains(tag)) {
            return this;
        }
        Set<PlotTag> changed = new TreeSet<>(tags);
        changed.add(tag);
        return new PlotListing(policy, hidden, changed);
    }

    /** The same listing without {@code tag}, which is itself when it was not wearing it. */
    public PlotListing withoutTag(PlotTag tag) {
        Objects.requireNonNull(tag, "tag");
        if (!tags.contains(tag)) {
            return this;
        }
        Set<PlotTag> changed = new TreeSet<>(tags);
        changed.remove(tag);
        return new PlotListing(policy, hidden, changed);
    }

    /**
     * An unmodifiable set in tag order.
     *
     * <p>{@code Set.copyOf} would do for the copying and not for the order: it is a hash set whose walk
     * order is salted per run, so the same plot would list its tags differently after a restart. A lore
     * line that shuffles between restarts is a defect an operator reports as a rendering bug.
     */
    private static Set<PlotTag> sorted(Set<PlotTag> tags) {
        return java.util.Collections.unmodifiableSet(new TreeSet<>(tags));
    }
}
