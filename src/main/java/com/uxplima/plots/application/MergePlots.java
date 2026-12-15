package com.uxplima.plots.application;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.MergeRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.merge.Merged;
import com.uxplima.plots.domain.merge.Side;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class MergePlots {

    @NullMarked
    public sealed interface Outcome {

        record Joined(Merged merged, PlotId taken, Set<PlotId> brought) implements Outcome {

            public Joined {
                brought = Set.copyOf(brought);
            }
        }

        record Parted(Set<PlotId> were) implements Outcome {}

        record NotClaimed(PlotId id) implements Outcome {}

        record NotTheirs(PlotId id) implements Outcome {}

        record AlreadyOne(Merged merged) implements Outcome {}

        record NotMerged(PlotId id) implements Outcome {}

        record TooMany(int most) implements Outcome {}
    }

    private final PlotRepository plots;
    private final MergeRepository merges;

    public MergePlots(PlotRepository plots, MergeRepository merges) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.merges = Objects.requireNonNull(merges, "merges");
    }

    public Optional<Merged> groupOf(PlotId id) {
        Objects.requireNonNull(id, "id");
        return merges.groupHolding(id);
    }

    public Outcome merge(UUID owner, PlotId here, Side side, int most) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(here, "here");
        Objects.requireNonNull(side, "side");

        PlotId neighbour = new PlotId(here.world(), side.from(here.coordinates()));
        Optional<Outcome> refused = theirs(owner, here).or(() -> theirs(owner, neighbour));
        if (refused.isPresent()) {
            return refused.get();
        }
        Optional<Merged> holding = merges.groupHolding(here);
        Optional<Merged> next = merges.groupHolding(neighbour);
        if (holding.isPresent()
                && next.isPresent()
                && holding.get().root().equals(next.get().root())) {
            return new Outcome.AlreadyOne(holding.get());
        }
        Set<PlotId> together = new LinkedHashSet<>();
        holding.ifPresentOrElse(group -> together.addAll(group.members()), () -> together.add(here));
        next.ifPresentOrElse(group -> together.addAll(group.members()), () -> together.add(neighbour));
        if (together.size() > most) {
            return new Outcome.TooMany(most);
        }
        PlotId root = holding.map(Merged::root).orElse(here);
        Merged joined = new Merged(root, together);
        merges.save(joined);
        return new Outcome.Joined(joined, neighbour, next.map(Merged::members).orElse(Set.of(neighbour)));
    }

    public Outcome unmerge(UUID owner, PlotId here) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(here, "here");

        Optional<Merged> holding = merges.groupHolding(here);
        if (holding.isEmpty()) {
            return new Outcome.NotMerged(here);
        }
        Optional<Outcome> refused = theirs(owner, holding.get().root());
        if (refused.isPresent()) {
            return refused.get();
        }
        merges.remove(holding.get().root());
        return new Outcome.Parted(holding.get().members());
    }

    private Optional<Outcome> theirs(UUID owner, PlotId id) {
        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return Optional.of(new Outcome.NotClaimed(id));
        }
        if (!held.get().isOwner(owner)) {
            return Optional.of(new Outcome.NotTheirs(id));
        }
        return Optional.empty();
    }
}
