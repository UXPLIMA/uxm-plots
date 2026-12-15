package com.uxplima.plots.domain;

import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record PlotListing(VisitPolicy policy, boolean hidden, Set<PlotTag> tags) {

    public static final PlotListing DEFAULT = new PlotListing(VisitPolicy.DEFAULT, false, Set.of());

    public PlotListing {
        Objects.requireNonNull(policy, "policy");
        Objects.requireNonNull(tags, "tags");
        tags = sorted(tags);
    }

    public boolean listed() {
        return !hidden;
    }

    public boolean wears(PlotTag tag) {
        Objects.requireNonNull(tag, "tag");
        return tags.contains(tag);
    }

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

    public PlotListing withTag(PlotTag tag) {
        Objects.requireNonNull(tag, "tag");
        if (tags.contains(tag)) {
            return this;
        }
        Set<PlotTag> changed = new TreeSet<>(tags);
        changed.add(tag);
        return new PlotListing(policy, hidden, changed);
    }

    public PlotListing withoutTag(PlotTag tag) {
        Objects.requireNonNull(tag, "tag");
        if (!tags.contains(tag)) {
            return this;
        }
        Set<PlotTag> changed = new TreeSet<>(tags);
        changed.remove(tag);
        return new PlotListing(policy, hidden, changed);
    }

    private static Set<PlotTag> sorted(Set<PlotTag> tags) {
        return java.util.Collections.unmodifiableSet(new TreeSet<>(tags));
    }
}
